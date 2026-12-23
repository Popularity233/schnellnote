package cn.benji.checklist

import android.app.Activity
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.time.LocalDate
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal class BackupTooLarge : IllegalArgumentException()
internal class UnknownBackupFormat : IllegalArgumentException()

/** V1: 8-byte versioned prefix, 16-byte salt, 12-byte nonce, ciphertext, 16-byte tag.
 * The entire header is authenticated. The input never selects the KDF work factor. */
internal object BackupCodec {
    const val MAX_PLAIN = 8 * 1024 * 1024
    private const val SALT = 16
    private const val NONCE = 12
    private const val TAG = 16
    private const val ITERATIONS = 600_000
    private val prefix = "SPRINT01".toByteArray(Charsets.US_ASCII)
    private val headerSize = prefix.size + SALT + NONCE
    private val maxFile = MAX_PLAIN + headerSize + TAG
    private val random = SecureRandom()

    private fun cipher(mode: Int, header: ByteArray, password: CharArray): Cipher {
        val salt = header.copyOfRange(prefix.size, prefix.size + SALT)
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        try {
            val raw = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            try {
                return Cipher.getInstance("AES/GCM/NoPadding").apply {
                    init(mode, SecretKeySpec(raw, "AES"),
                        GCMParameterSpec(TAG * 8, header, prefix.size + SALT, NONCE))
                    updateAAD(header)
                }
            } finally {
                raw.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }

    fun encrypt(json: String, password: CharArray): ByteArray {
        if (json.length > MAX_PLAIN) throw BackupTooLarge()
        val bytes = json.toByteArray(Charsets.UTF_8)
        try {
            if (bytes.size > MAX_PLAIN) throw BackupTooLarge()
            val header = ByteArray(headerSize)
            random.nextBytes(header)
            prefix.copyInto(header)
            return header + cipher(Cipher.ENCRYPT_MODE, header, password).doFinal(bytes)
        } finally {
            bytes.fill(0)
        }
    }

    fun decrypt(file: ByteArray, password: CharArray): String {
        if (file.size > maxFile) throw BackupTooLarge()
        if (file.size < headerSize + TAG || !file.copyOf(prefix.size).contentEquals(prefix)) {
            throw UnknownBackupFormat()
        }
        val header = file.copyOf(headerSize)
        val clear = cipher(Cipher.DECRYPT_MODE, header, password)
            .doFinal(file, headerSize, file.size - headerSize)
        return try {
            clear.decodeToString(throwOnInvalidSequence = true)
        } finally {
            clear.fill(0)
        }
    }

    /** Providers may omit or misreport size. Enforce the limit as bytes arrive. */
    fun read(input: InputStream): ByteArray {
        val result = ByteArrayOutputStream()
        val block = ByteArray(8192)
        while (true) {
            val count = input.read(block, 0, minOf(block.size, maxFile - result.size() + 1))
            if (count == -1) break
            if (count == 0) throw IOException()
            if (result.size() + count > maxFile) throw BackupTooLarge()
            result.write(block, 0, count)
        }
        return result.toByteArray()
    }
}

private data class BackupPrompt(val export: Boolean, val uri: Uri? = null)

private fun documentIntent(export: Boolean) =
    Intent(if (export) Intent.ACTION_CREATE_DOCUMENT else Intent.ACTION_OPEN_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        putExtra(Intent.EXTRA_LOCAL_ONLY, true)
        type = if (export) "application/octet-stream" else "*/*"
        if (export) putExtra(Intent.EXTRA_TITLE, "便签备份-${LocalDate.now()}.sprint")
    }

private suspend fun writeDocument(resolver: ContentResolver, uri: Uri, bytes: ByteArray) =
    withContext(Dispatchers.IO) {
        val out = resolver.openOutputStream(uri, "wt") ?: throw IOException()
        out.use { it.write(bytes) }
    }

@Composable
fun BackupHost(
    exportData: suspend () -> String,
    importData: suspend (String) -> Unit,
    content: @Composable (backup: () -> Unit, restore: () -> Unit) -> Unit
) {
    val resolver = LocalContext.current.applicationContext.contentResolver
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf<BackupPrompt?>(null) }
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf<String?>(null) }

    fun runTask(label: String, action: suspend () -> Unit) {
        busy = label
        scope.launch {
            try {
                action()
            } catch (cancel: CancellationException) {
                throw cancel
            } catch (_: BackupTooLarge) {
                message = "备份超过大小限制。便签和历史记录合计最多支持 8 MiB。"
            } catch (_: UnknownBackupFormat) {
                message = "无法识别备份文件。请选择本应用导出的 .sprint 文件。"
            } catch (_: GeneralSecurityException) {
                message = if (label == "正在导入") "密码错误或备份文件已损坏。" else "无法加密备份，请重试。"
            } catch (_: IOException) {
                message = "文件读写失败，请检查存储空间和文件权限。"
            } catch (_: Exception) {
                message = "操作未完成，请检查备份内容或系统文件选择器后重试。"
            } finally {
                busy = null
            }
        }
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val bytes = pending
        pending = null
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data
            when {
                uri == null || uri.scheme != ContentResolver.SCHEME_CONTENT -> message = "请选择本机存储位置。"
                // Configuration or process recreation can discard the encrypted buffer.
                bytes == null -> prompt = BackupPrompt(true, uri)
                else -> runTask("正在保存") {
                    writeDocument(resolver, uri, bytes)
                    message = "加密备份已保存。请妥善保管密码。"
                }
            }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data
            if (uri == null || uri.scheme != ContentResolver.SCHEME_CONTENT) {
                message = "请选择本机的备份文件。"
            } else {
                prompt = BackupPrompt(false, uri)
            }
        }
    }

    content({ prompt = BackupPrompt(true) }, { prompt = BackupPrompt(false) })

    prompt?.let { request ->
        val export = request.export
        val uri = request.uri
        val askPassword = export || uri != null
        // Passwords are never saved in bundles, preferences, files or log messages.
        var password by remember(request) { mutableStateOf("") }
        var repeat by remember(request) { mutableStateOf("") }
        fun dismiss() {
            password = ""
            repeat = ""
            prompt = null
        }
        val enabled = !askPassword || (password.isNotBlank() &&
            (!export || (password.length >= 8 && password == repeat)))
        AlertDialog(
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
            onDismissRequest = { dismiss() },
            title = { Text(if (export) "导出加密备份" else "导入加密备份") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (uri == null) {
                        Text("系统文件选择器可能包含云盘。为保护隐私，请只选择本机存储。")
                    }
                    Text(if (export) "备份包含便签和使用历史。密码至少 8 位，忘记后无法找回。"
                        else "导入时将添加便签及历史记录的副本，保留现有内容。重复导入会产生重复便签。")
                    if (askPassword) {
                        OutlinedTextField(
                            value = password, onValueChange = { password = it },
                            label = { Text(if (export) "设置备份密码" else "输入备份密码") },
                            singleLine = true, visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password,
                                imeAction = if (export) ImeAction.Next else ImeAction.Done)
                        )
                        if (export) {
                            OutlinedTextField(
                                value = repeat, onValueChange = { repeat = it },
                                label = { Text("再次输入密码") },
                                singleLine = true, visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done)
                            )
                            if (repeat.isNotEmpty() && password != repeat) {
                                Text("两次密码不一致", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = enabled, onClick = {
                    val secret = password.toCharArray()
                    dismiss()
                    runTask(if (export) "正在加密" else "正在导入") {
                        try {
                            if (export) {
                                val json = exportData()
                                val bytes = withContext(Dispatchers.IO) { BackupCodec.encrypt(json, secret) }
                                if (uri == null) {
                                    pending = bytes
                                    try {
                                        save.launch(documentIntent(true))
                                    } catch (e: Exception) {
                                        pending = null
                                        throw e
                                    }
                                } else {
                                    writeDocument(resolver, uri, bytes)
                                    message = "加密备份已保存。请妥善保管密码。"
                                }
                            } else if (uri == null) {
                                open.launch(documentIntent(false))
                            } else {
                                val json = withContext(Dispatchers.IO) {
                                    val stream = resolver.openInputStream(uri) ?: throw IOException()
                                    val bytes = stream.use { BackupCodec.read(it) }
                                    BackupCodec.decrypt(bytes, secret)
                                }
                                importData(json)
                                message = "已导入便签和使用历史，原有便签已保留。"
                            }
                        } finally {
                            secret.fill(0.toChar())
                        }
                    }
                }) {
                    Text(when {
                        export && uri == null -> "选择保存位置"
                        export -> "加密并保存"
                        uri == null -> "选择备份文件"
                        else -> "导入副本"
                    })
                }
            },
            dismissButton = { TextButton(onClick = { dismiss() }) { Text("取消") } }
        )
    }
    busy?.let { label ->
        AlertDialog(onDismissRequest = {}, confirmButton = {}, text = {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                Text(label)
            }
        })
    }
    message?.let { detail ->
        AlertDialog(onDismissRequest = { message = null }, text = { Text(detail) },
            confirmButton = { TextButton(onClick = { message = null }) { Text("知道了") } })
    }
}
