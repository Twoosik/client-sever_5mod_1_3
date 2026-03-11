package com.example.a5_prac1_2

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import android.graphics.BitmapFactory

data class PhotoItem(
    val fileName: String,
    val file: File,
    val createdAt: Long
)

class PhotoGalleryViewModel(private val context: Context) : ViewModel() {
    private val _photos = mutableStateListOf<PhotoItem>()
    val photos: List<PhotoItem> get() = _photos

    init {
        scanPhotos()
    }

    fun scanPhotos() {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        val files = dir?.listFiles()
            ?.filter { it.isFile && it.extension.lowercase() == "jpg" }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()

        _photos.clear()
        _photos.addAll(
            files.map {
                PhotoItem(
                    fileName = it.name,
                    file = it,
                    createdAt = it.lastModified()
                )
            }
        )
    }

    fun addPhoto(file: File) {
        _photos.add(
            0,
            PhotoItem(
                fileName = file.name,
                file = file,
                createdAt = file.lastModified()
            )
        )
    }

    fun createNewPhotoFile(): File {
        val picturesDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES)
            ?: throw IOException("Не удалось получить папку для фото")

        if (!picturesDir.exists()) {
            picturesDir.mkdirs()
        }

        val fileName = "IMG_${
            SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        }.jpg"

        return File(picturesDir, fileName)
    }

    fun exportToGallery(file: File) {
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(
                    MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/MyAppImported"
                )
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues) ?: return

        resolver.openOutputStream(uri).use { output ->
            file.inputStream().use { input ->
                input.copyTo(output!!)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            contentValues.clear()
            contentValues.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, contentValues, null, null)
        }
    }
}

class PhotoGalleryViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return PhotoGalleryViewModel(context.applicationContext) as T
    }
}

@Composable
fun PhotoGalleryApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: PhotoGalleryViewModel = viewModel(
        factory = PhotoGalleryViewModelFactory(context)
    )

    var tempPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var tempPhotoFile by remember { mutableStateOf<File?>(null) }
    var selectedForExport by remember { mutableStateOf<PhotoItem?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && tempPhotoFile != null) {
            viewModel.addPhoto(tempPhotoFile!!)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val file = viewModel.createNewPhotoFile()
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                file
            )
            tempPhotoFile = file
            tempPhotoUri = uri
            cameraLauncher.launch(uri)
        }
    }

    fun startCamera() {
        val cameraGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        if (cameraGranted) {
            val file = viewModel.createNewPhotoFile()
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                file
            )
            tempPhotoFile = file
            tempPhotoUri = uri
            cameraLauncher.launch(uri)
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    PhotoGalleryScreen(
        photos = viewModel.photos,
        snackbarHostState = snackbarHostState,
        onTakePhoto = ::startCamera,
        onExportClick = { selectedForExport = it }
    )

    if (selectedForExport != null) {
        AlertDialog(
            onDismissRequest = { selectedForExport = null },
            title = { Text("Экспортировать фото?") },
            text = { Text("Фото будет добавлено в общую галерею устройства.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.exportToGallery(selectedForExport!!.file)
                        selectedForExport = null
                        scope.launch {
                            snackbarHostState.showSnackbar("Фото добавлено в галерею")
                        }
                    }
                ) {
                    Text("Экспорт")
                }
            },
            dismissButton = {
                TextButton(onClick = { selectedForExport = null }) {
                    Text("Отмена")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoGalleryScreen(
    photos: List<PhotoItem>,
    snackbarHostState: SnackbarHostState,
    onTakePhoto: () -> Unit,
    onExportClick: (PhotoItem) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Фотогалерея") })
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onTakePhoto) {
                Icon(
                    painter = painterResource(android.R.drawable.ic_menu_camera),
                    contentDescription = "Сделать фото"
                )
            }
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) { padding ->
        if (photos.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "У вас пока нет фото",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Сделайте первое фото",
                    modifier = Modifier.padding(top = 8.dp, bottom = 16.dp)
                )
                Button(onClick = onTakePhoto) {
                    Text("Сделать первое фото")
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(photos, key = { it.fileName }) { photo ->
                    PhotoGridItem(
                        photo = photo,
                        onClick = {},
                        onLongClick = { onExportClick(photo) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoGridItem(
    photo: PhotoItem,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val bitmap = remember(photo.file.absolutePath) {
        BitmapFactory.decodeFile(photo.file.absolutePath)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = photo.fileName,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(android.R.drawable.ic_menu_gallery),
                    contentDescription = null,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}