package com.jarvis.ai

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.zip.ZipInputStream

object VoskModelManager {

    private const val MODEL_NAME = "vosk-model-small-ru-0.22"
    private const val MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-ru-0.22.zip"
    private const val MODEL_SHA256 = "961d5ff98a17f4aa6de69864d0aa71fa5bac682301d2b5d17a3f24c5c99a46d4"

    private fun calculateSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun downloadArchive(destination: File) {
        val connection = URL(MODEL_URL).openConnection() as HttpURLConnection
        connection.connectTimeout = 30000
        connection.readTimeout = 60000
        connection.requestMethod = "GET"

        try {
            connection.connect()
            check(connection.responseCode == HttpURLConnection.HTTP_OK) {
                "Download failed: ${connection.responseCode}"
            }
            connection.inputStream.use { input ->
                FileOutputStream(destination).use { output ->
                    input.copyTo(output)
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun extractArchive(archive: File, destination: File) {
        val root = destination.canonicalFile
        ZipInputStream(archive.inputStream().buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val output = File(root, entry.name).canonicalFile
                check(output.toPath().startsWith(root.toPath())) {
                    "Unsafe archive entry: ${entry.name}"
                }

                if (entry.isDirectory) {
                    output.mkdirs()
                } else {
                    output.parentFile?.mkdirs()
                    FileOutputStream(output).use { stream ->
                        zip.copyTo(stream)
                    }
                }
                zip.closeEntry()
            }
        }
    }

    fun installModel(context: Context) {
        if (isModelInstalled(context)) return

        val archive = File(context.cacheDir, "vosk-model.zip")
        val modelDirectory = getModelDirectory(context)
        val parent = modelDirectory.parentFile ?: error("Invalid model directory")

        try {
            downloadArchive(archive)

            check(calculateSha256(archive) == MODEL_SHA256) {
                "Model archive SHA-256 mismatch"
            }

            val staging = File(parent, "$MODEL_NAME.tmp")
            staging.deleteRecursively()
            staging.mkdirs()

            try {
                extractArchive(archive, staging)
                val extractedModel = File(staging, MODEL_NAME)
                check(File(extractedModel, "am/final.mdl").isFile &&
                      File(extractedModel, "graph/HCLr.fst").isFile &&
                      File(extractedModel, "conf/model.conf").isFile) {
                    "Model files are incomplete"
                }

                modelDirectory.deleteRecursively()
                check(extractedModel.renameTo(modelDirectory)) {
                    "Could not move model into place"
                }
            } finally {
                staging.deleteRecursively()
            }
        } finally {
            archive.delete()
        }

        check(isModelInstalled(context)) { "Model installation failed" }
    }

    fun getModelDirectory(context: Context): File {
        return File(context.filesDir, MODEL_NAME)
    }

    fun isModelInstalled(context: Context): Boolean {
        val model = getModelDirectory(context)

        return File(model, "am/final.mdl").isFile &&
                File(model, "graph/HCLr.fst").isFile &&
                File(model, "conf/model.conf").isFile
    }
}
