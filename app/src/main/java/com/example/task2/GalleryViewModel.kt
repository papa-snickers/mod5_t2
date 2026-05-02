package com.example.task2

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.mutableStateListOf
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class GalleryViewModel : ViewModel() {

    // Список файлов фото (показывается в сетке)
    val photos = mutableStateListOf<File>()

    // Временный файл, в который камера будет писать снимок
    private var pendingPhotoFile: File? = null

    /**
     * Загружает все фото из папки при старте приложения.
     * getExternalFilesDir(DIRECTORY_PICTURES) — внешнее app-specific хранилище.
     */
    fun loadPhotos(context: Context) {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: return
        val files = dir.listFiles { f -> f.extension.lowercase() == "jpg" }
            ?: emptyArray()
        photos.clear()
        // Сортируем от новых к старым по имени файла (имя содержит timestamp)
        photos.addAll(files.sortedByDescending { it.name })
    }

    /**
     * Создаёт пустой файл с именем IMG_yyyyMMdd_HHmmss.jpg
     * и возвращает Uri для передачи в Intent камеры через FileProvider.
     */
    fun createPhotoUri(context: Context): Uri? {
        val timeStamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val fileName = "IMG_$timeStamp.jpg"
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: return null
        val file = File(dir, fileName)
        pendingPhotoFile = file
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    /**
     * Вызывается после успешного снимка.
     * Добавляет файл в начало списка без пересканирования папки.
     */
    fun onPhotoCaptured() {
        val file = pendingPhotoFile ?: return
        if (file.exists() && file.length() > 0) {
            photos.add(0, file)
        }
        pendingPhotoFile = null
    }

    /**
     * Экспортирует фото в общую галерею через MediaStore (рекомендуемый способ Android 10+).
     * Возвращает true при успехе, false при ошибке.
     */
    fun exportToGallery(context: Context, file: File): Boolean {
        return try {
            val contentValues = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/MyApp"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }

            val uri = context.contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                contentValues
            ) ?: return false

            context.contentResolver.openOutputStream(uri).use { output ->
                file.inputStream().use { input ->
                    input.copyTo(output!!)
                }
            }

            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            context.contentResolver.update(uri, contentValues, null, null)

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }
}