package com.example.data.shell

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Parcel
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

data class ShizukuProbeResult(
    val installed: Boolean = false,
    val binderAlive: Boolean = false,
    val permissionGranted: Boolean = false,
)

/**
 * Pure Android SDK ContentProvider + Binder IPC bridge for Shizuku (`moe.shizuku.privileged.api`).
 * Avoids external uncached Maven AAR dependencies while still detecting Shizuku installation,
 * querying the live binder from `moe.shizuku.privileged.api.shizuku`, verifying API_V23
 * permission, and executing shell commands through IShizukuService when authorized.
 */
class ShizukuShellBridge(private val context: Context) {

    @Volatile
    private var cachedBinder: IBinder? = null

    fun isShizukuInstalled(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Throwable) {
            false
        }
    }

    suspend fun probe(): ShizukuProbeResult = withContext(Dispatchers.IO) {
        val installed = isShizukuInstalled()
        if (!installed) {
            cachedBinder = null
            return@withContext ShizukuProbeResult(installed = false)
        }
        val binder = acquireBinder()
        val binderAlive = binder?.isBinderAlive == true
        val manifestPermission = try {
            context.checkSelfPermission(SHIZUKU_PERMISSION) == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        }
        val servicePerm = if (binderAlive) queryServicePermission(binder!!) else false
        ShizukuProbeResult(
            installed = true,
            binderAlive = binderAlive,
            permissionGranted = manifestPermission || servicePerm,
        )
    }

    suspend fun execute(command: String): ShellCommandResult = withContext(Dispatchers.IO) {
        val binder = acquireBinder()
            ?: return@withContext ShellCommandResult(
                success = false,
                stderr = "Shizuku service binder unavailable",
                transportUsed = ShellTransport.NONE,
            )
        if (!binder.isBinderAlive) {
            cachedBinder = null
            return@withContext ShellCommandResult(
                success = false,
                stderr = "Shizuku binder disconnected",
                transportUsed = ShellTransport.NONE,
            )
        }

        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(SHIZUKU_SERVICE_DESCRIPTOR)
            data.writeStringArray(arrayOf("sh", "-c", command))
            data.writeStringArray(null)
            data.writeString(null)
            val transacted = binder.transact(TRANSACTION_NEW_PROCESS, data, reply, 0)
            if (!transacted) {
                return@withContext ShellCommandResult(
                    success = false,
                    stderr = "Shizuku binder rejected transaction",
                    transportUsed = ShellTransport.SHIZUKU,
                )
            }
            reply.readException()
            val remoteProcess = reply.readStrongBinder()
                ?: return@withContext ShellCommandResult(
                    success = false,
                    stderr = "Shizuku returned null IRemoteProcess",
                    transportUsed = ShellTransport.SHIZUKU,
                )
            val stdout = readRemoteStream(remoteProcess, REMOTE_PROC_INPUT_STREAM)
            val stderr = readRemoteStream(remoteProcess, REMOTE_PROC_ERROR_STREAM)
            val exitCode = waitForRemoteProcess(remoteProcess)
            destroyRemoteProcess(remoteProcess)
            ShellCommandResult(
                success = exitCode == 0,
                exitCode = exitCode,
                stdout = stdout,
                stderr = stderr,
                transportUsed = ShellTransport.SHIZUKU,
            )
        } catch (t: SecurityException) {
            ShellCommandResult(
                success = false,
                stderr = t.message ?: "Shizuku permission denied",
                transportUsed = ShellTransport.SHIZUKU,
            )
        } catch (t: Throwable) {
            ShellCommandResult(
                success = false,
                stderr = t.message ?: "Shizuku IPC error",
                transportUsed = ShellTransport.SHIZUKU,
            )
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun acquireBinder(): IBinder? {
        val existing = cachedBinder
        if (existing != null && existing.isBinderAlive) return existing
        return try {
            val extras = Bundle().apply {
                putString("moe.shizuku.privileged.api.intent.extra.BINDER", context.packageName)
            }
            val result = context.contentResolver.call(
                Uri.parse("content://$SHIZUKU_PROVIDER_AUTHORITY"),
                "sendUserService",
                null,
                extras,
            )
            val binder = result?.let { extractBinder(it) } ?: run {
                val getBinderRes = context.contentResolver.call(
                    Uri.parse("content://$SHIZUKU_PROVIDER_AUTHORITY"),
                    "getBinder",
                    null,
                    null,
                )
                getBinderRes?.let { extractBinder(it) }
            }
            cachedBinder = binder
            binder
        } catch (_: Throwable) {
            null
        }
    }

    private fun extractBinder(bundle: Bundle): IBinder? {
        return bundle.getBinder("moe.shizuku.privileged.api.intent.extra.BINDER")
            ?: bundle.getBinder("binder")
    }

    private fun queryServicePermission(binder: IBinder): Boolean {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(SHIZUKU_SERVICE_DESCRIPTOR)
            val ok = binder.transact(TRANSACTION_CHECK_SELF_PERMISSION, data, reply, 0)
            if (!ok) return false
            reply.readException()
            reply.readInt() == PackageManager.PERMISSION_GRANTED
        } catch (_: Throwable) {
            false
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun readRemoteStream(remote: IBinder, transactionCode: Int): String {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(REMOTE_PROCESS_DESCRIPTOR)
            if (!remote.transact(transactionCode, data, reply, 0)) return ""
            reply.readException()
            val pfd = if (reply.readInt() != 0) {
                ParcelFileDescriptor.CREATOR.createFromParcel(reply)
            } else {
                null
            }
            pfd?.use { descriptor ->
                ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { stream ->
                    BufferedReader(InputStreamReader(stream)).readText().trim()
                }
            }.orEmpty()
        } catch (_: Throwable) {
            ""
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun waitForRemoteProcess(remote: IBinder): Int {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(REMOTE_PROCESS_DESCRIPTOR)
            if (!remote.transact(REMOTE_PROC_WAIT_FOR, data, reply, 0)) return -1
            reply.readException()
            reply.readInt()
        } catch (_: Throwable) {
            -1
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    private fun destroyRemoteProcess(remote: IBinder) {
        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        try {
            data.writeInterfaceToken(REMOTE_PROCESS_DESCRIPTOR)
            remote.transact(REMOTE_PROC_DESTROY, data, reply, 0)
        } catch (_: Throwable) {
            // Best-effort cleanup
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val SHIZUKU_PERMISSION = "moe.shizuku.permission.API_V23"
        private const val SHIZUKU_PROVIDER_AUTHORITY = "moe.shizuku.privileged.api.shizuku"
        private const val SHIZUKU_SERVICE_DESCRIPTOR = "moe.shizuku.server.IShizukuService"
        private const val REMOTE_PROCESS_DESCRIPTOR = "moe.shizuku.server.IRemoteProcess"

        // AIDL transaction codes matching IShizukuService / IRemoteProcess v13
        private const val TRANSACTION_NEW_PROCESS = IBinder.FIRST_CALL_TRANSACTION + 7
        private const val TRANSACTION_CHECK_SELF_PERMISSION = IBinder.FIRST_CALL_TRANSACTION + 11
        private const val REMOTE_PROC_INPUT_STREAM = IBinder.FIRST_CALL_TRANSACTION + 1
        private const val REMOTE_PROC_ERROR_STREAM = IBinder.FIRST_CALL_TRANSACTION + 2
        private const val REMOTE_PROC_WAIT_FOR = IBinder.FIRST_CALL_TRANSACTION + 4
        private const val REMOTE_PROC_DESTROY = IBinder.FIRST_CALL_TRANSACTION + 6
    }
}
