package technology.lse.godotscrcpy.scrcpy

import android.content.Context
import dadb.AdbKeyPair
import java.io.File

private const val ADB_KEYS_FOLDER = "adbkeys"
private const val ADB_PUBLIC_KEY_FILENAME = "adbkey.pub"
private const val ADB_PRIVATE_KEY_FILENAME = "adbkey.prv"

fun Context.setupAdbKeys(): AdbKeyPair {
    val keyDirectory = File(filesDir, ADB_KEYS_FOLDER).apply { mkdirs() }
    val privateKeyFile = File(keyDirectory, ADB_PRIVATE_KEY_FILENAME)
    val publicKeyFile = File(keyDirectory, ADB_PUBLIC_KEY_FILENAME)
    if (!privateKeyFile.exists() || !publicKeyFile.exists()) {
        AdbKeyPair.generate(privateKeyFile, publicKeyFile)
    }
    return AdbKeyPair.read(privateKeyFile, publicKeyFile)
}
