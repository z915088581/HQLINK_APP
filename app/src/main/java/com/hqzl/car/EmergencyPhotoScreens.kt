package com.hqzl.car

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun openSosMap(ctx: Context, addr: String, lat: Double?, lng: Double?, name: String = "") {
    try {
        val uri = if (lat != null && lng != null) {
            Uri.parse("geo:$lat,$lng?q=$lat,$lng(${Uri.encode(name.ifEmpty { addr })})")
        } else {
            Uri.parse("geo:0,0?q=${Uri.encode(addr)}")
        }
        val i = Intent(Intent.ACTION_VIEW, uri)
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(i)
    } catch (_: Exception) {
        hqToast(ctx, "未找到可用的地图应用")
    }
}

/* ============================================================
   停车拍照：本地保存最多 9 张（沿用旧版 162 的 files/parkphotos 目录，老照片可直接读到）
   ============================================================ */
internal data class LocalParkPhoto(val id: String, val file: File, val ts: Long, val index: Int) {
    val name: String get() = "停车照片 ${index + 1}"
}

internal object ParkPhotoStore {
    const val MAX = 9

    fun dir(ctx: Context): File = File(ctx.filesDir, "parkphotos").apply { mkdirs() }

    fun list(ctx: Context): List<LocalParkPhoto> {
        val files = dir(ctx).listFiles { f -> f.isFile && f.name.endsWith(".jpg") } ?: return emptyList()
        return files.sortedByDescending { it.lastModified() }.take(MAX).mapIndexed { i, f ->
            LocalParkPhoto(f.name.removeSuffix(".jpg"), f, f.lastModified(), i)
        }
    }

    fun newFile(ctx: Context): File {
        var ts = System.currentTimeMillis()
        var f = File(dir(ctx), "$ts.jpg")
        while (f.exists()) {
            ts++
            f = File(dir(ctx), "$ts.jpg")
        }
        return f
    }

    fun delete(ctx: Context, id: String): Boolean {
        if (!id.matches(Regex("[0-9]{6,20}"))) return false
        return File(dir(ctx), "$id.jpg").delete()
    }
}

private fun exifOrientation(file: File): Int = try {
    ExifInterface(file.absolutePath).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
} catch (_: Exception) {
    ExifInterface.ORIENTATION_NORMAL
}

private fun rotateByExif(src: Bitmap, orientation: Int): Bitmap {
    val m = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
        ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
        ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            m.postRotate(90f); m.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            m.postRotate(270f); m.postScale(-1f, 1f)
        }
        else -> return src
    }
    return try {
        Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true).also { if (it !== src) src.recycle() }
    } catch (_: Exception) {
        src
    }
}

private fun decodeFileScaled(file: File, maxEdge: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        rotateByExif(raw, exifOrientation(file))
    } catch (_: Exception) {
        null
    }
}

internal fun decodeUriScaled(ctx: Context, uri: Uri, maxEdge: Int): Bitmap? {
    return try {
        val orientation = ctx.contentResolver.openInputStream(uri)?.use { ins ->
            ExifInterface(ins).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxEdge) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        rotateByExif(raw, orientation)
    } catch (_: Exception) {
        null
    }
}

/** 与旧版 162 一致：最长边 1600、JPEG 84；超过 4.5MB 时继续等比缩小（最低到 720 附近）。 */
private fun writeCompressedJpeg(src: Bitmap, out: File): Boolean {
    try {
        var bmp: Bitmap = src
        val scale = min(1f, 1600f / max(bmp.width, bmp.height).toFloat())
        if (scale < 1f) {
            val nw = max(1, (bmp.width * scale).roundToInt())
            val nh = max(1, (bmp.height * scale).roundToInt())
            bmp = Bitmap.createScaledBitmap(bmp, nw, nh, true)
        }
        var quality = 84
        var guard = 0
        while (true) {
            // 先铺白底，避免 PNG 透明区域变黑
            val flat = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
            val cv = android.graphics.Canvas(flat)
            cv.drawColor(android.graphics.Color.WHITE)
            cv.drawBitmap(bmp, 0f, 0f, null)
            val bos = ByteArrayOutputStream()
            flat.compress(Bitmap.CompressFormat.JPEG, quality, bos)
            flat.recycle()
            val bytes = bos.toByteArray()
            if (bytes.size <= 4.5 * 1024 * 1024 || max(bmp.width, bmp.height) <= 720 || guard >= 4) {
                out.parentFile?.mkdirs()
                out.outputStream().use { it.write(bytes) }
                if (bmp !== src) bmp.recycle()
                return true
            }
            guard++
            val nw = max(1, (bmp.width * 0.76f).roundToInt())
            val nh = max(1, (bmp.height * 0.76f).roundToInt())
            val next = Bitmap.createScaledBitmap(bmp, nw, nh, true)
            if (bmp !== src) bmp.recycle()
            bmp = next
            quality = 78
        }
    } catch (_: Exception) {
        return false
    }
}

private fun importParkFile(ctx: Context, uri: Uri, target: File): Boolean {
    val bmp = decodeUriScaled(ctx, uri, 1600) ?: return false
    return try {
        writeCompressedJpeg(bmp, target)
    } finally {
        bmp.recycle()
    }
}

private fun compressExistingParkFile(file: File): Boolean {
    val bmp = decodeFileScaled(file, 1600) ?: return false
    return try {
        writeCompressedJpeg(bmp, file)
    } finally {
        bmp.recycle()
    }
}

@Composable
private fun rememberParkBitmap(file: File, maxEdge: Int): ImageBitmap? {
    var bmp by remember(file.absolutePath, file.lastModified(), maxEdge) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(file.absolutePath, file.lastModified(), maxEdge) {
        bmp = withContext(Dispatchers.IO) {
            decodeFileScaled(file, maxEdge)?.asImageBitmap()
        }
    }
    return bmp
}

@Composable
internal fun ParkPhotoPageBody(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var photos by remember { mutableStateOf<List<LocalParkPhoto>>(emptyList()) }
    var busyText by remember { mutableStateOf<String?>(null) }
    var deleteArmId by remember { mutableStateOf<String?>(null) }
    var lightbox by remember { mutableStateOf(-1) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun reload() {
        scope.launch {
            val list = withContext(Dispatchers.IO) { ParkPhotoStore.list(ctx) }
            photos = list
            if (lightbox >= list.size) lightbox = -1
        }
    }

    LaunchedEffect(Unit) { reload() }

    // 删除二次确认 2.6 秒后自动还原（与旧版 162 一致）
    LaunchedEffect(deleteArmId) {
        val id = deleteArmId ?: return@LaunchedEffect
        kotlinx.coroutines.delay(2600)
        if (deleteArmId == id) deleteArmId = null
    }

    fun doDelete(id: String) {
        if (busyText != null) { hqToast(ctx, "正在处理，请稍候"); return }
        scope.launch {
            busyText = "正在删除…"
            val ok = withContext(Dispatchers.IO) { ParkPhotoStore.delete(ctx, id) }
            busyText = null
            deleteArmId = null
            if (ok) {
                reload()
                hqToast(ctx, "已删除照片")
            } else {
                hqToast(ctx, "删除失败")
            }
        }
    }

    fun canAdd(): Boolean {
        if (busyText != null) { hqToast(ctx, "正在上传，请稍候"); return false }
        if (photos.size >= ParkPhotoStore.MAX) {
            hqToast(ctx, "已上传 9 张，请先删除一张后再添加")
            return false
        }
        return true
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (ok && file != null && file.length() > 0) {
            scope.launch {
                busyText = "正在处理照片…"
                val saved = withContext(Dispatchers.IO) { compressExistingParkFile(file) }
                busyText = null
                if (saved) {
                    reload()
                    hqToast(ctx, "已保存 1 张照片")
                } else {
                    file.delete()
                    hqToast(ctx, "照片保存失败")
                }
            }
        } else {
            file?.delete()
        }
    }

    fun launchCamera() {
        if (!canAdd()) return
        try {
            val file = ParkPhotoStore.newFile(ctx)
            val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.parkfile", file)
            pendingCameraFile = file
            takePicture.launch(uri)
        } catch (_: Exception) {
            pendingCameraFile?.delete()
            pendingCameraFile = null
            hqToast(ctx, "未找到可用的相机应用")
        }
    }

    val requestCamera = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera() else hqToast(ctx, "需要相机权限才能拍照上传")
    }

    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNullOrEmpty()) return@rememberLauncherForActivityResult
        if (!canAdd()) return@rememberLauncherForActivityResult
        scope.launch {
            val remain = ParkPhotoStore.MAX - photos.size
            val arr = uris.take(remain)
            var done = 0
            var fail = 0
            busyText = "正在处理并上传 1/${arr.size}…"
            for ((i, u) in arr.withIndex()) {
                busyText = "正在处理并上传 ${i + 1}/${arr.size}…"
                val target = withContext(Dispatchers.IO) { ParkPhotoStore.newFile(ctx) }
                val ok = withContext(Dispatchers.IO) { importParkFile(ctx, u, target) }
                if (ok) {
                    done++
                    reload()
                } else {
                    target.delete()
                    fail++
                }
            }
            busyText = null
            if (done > 0) {
                hqToast(ctx, if (fail > 0) "已上传 $done 张，$fail 张未成功" else "已上传 $done 张照片")
            } else if (fail > 0) {
                hqToast(ctx, "上传失败")
            }
        }
    }

    Box(Modifier.fillMaxSize().background(Bg0.copy(alpha = 0.92f))) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Default.ArrowBack, Ink, onBack)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("停车拍照", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
                    Spacer(Modifier.height(3.dp))
                    GoldRule()
                }
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("已保存 ", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("${photos.size}", color = Gold, fontSize = 18.sp, fontWeight = FontWeight.Black)
                    Text("/${ParkPhotoStore.MAX} 张 · 最多九张，不要求传满", color = Ink2, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(14.dp))

                if (photos.isEmpty()) {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Chip).border(1.dp, CardLine, RoundedCornerShape(20.dp)).padding(vertical = 20.dp, horizontal = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("还没有停车照片", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text("最多 9 张，不强制传满；先拍一张也可以", color = Ink3, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }

                val tiles = ArrayList<Any>()
                photos.forEach { tiles.add(it) }
                if (photos.size < ParkPhotoStore.MAX) tiles.add("add")
                tiles.chunked(3).forEach { row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { item ->
                            Box(Modifier.weight(1f).aspectRatio(1f)) {
                                if (item is LocalParkPhoto) {
                                    val bmp = rememberParkBitmap(item.file, 520)
                                    Box(
                                        Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(Chip)
                                            .border(1.dp, CardLine, RoundedCornerShape(16.dp)).thTap { lightbox = item.index }
                                    ) {
                                        if (bmp != null) {
                                            Image(bmp, item.name, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
                                        } else {
                                            Text("读取中…", color = Ink3, fontSize = 11.sp, modifier = Modifier.align(Alignment.Center))
                                        }
                                    }
                                    val armed = deleteArmId == item.id
                                    Box(
                                        Modifier.align(Alignment.TopEnd).padding(6.dp)
                                            .clip(RoundedCornerShape(13.dp))
                                            .background(if (armed) Color(0xFFD7263D) else Color(0x99000000))
                                            .thTap { if (armed) doDelete(item.id) else deleteArmId = item.id }
                                            .padding(horizontal = if (armed) 8.dp else 6.dp, vertical = 5.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (armed) Text("删除?", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        else Icon(Icons.Default.Close, "删除照片", tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                } else {
                                    Box(
                                        Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)).background(Chip)
                                            .border(1.dp, CardLine, RoundedCornerShape(16.dp))
                                            .thTap { if (canAdd()) pickImages.launch("image/*") },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Icon(Icons.Default.PhotoCamera, "添加照片", tint = Gold, modifier = Modifier.size(24.dp))
                                            Spacer(Modifier.height(5.dp))
                                            Text("添加照片", color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text("还可上传 ${ParkPhotoStore.MAX - photos.size} 张", color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                                        }
                                    }
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                busyText?.let { t ->
                    Spacer(Modifier.height(2.dp))
                    Text(t, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val busy = busyText != null
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp))
                            .background(Brush.linearGradient(listOf(Gold, Gold2)))
                            .thTap(enabled = !busy) {
                                if (canAdd()) requestCamera.launch(android.Manifest.permission.CAMERA)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PhotoCamera, null, tint = PillOnInk, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("拍照上传", color = PillOnInk, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp)).background(Chip)
                            .border(1.dp, CardLine, RoundedCornerShape(24.dp))
                            .thTap(enabled = !busy) { if (canAdd()) pickImages.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.PhotoLibrary, null, tint = Ink, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("从相册选", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    "最多保存 9 张，照片仅保存在本机应用目录；旧版 162 保存的照片会直接显示在这里。",
                    color = Ink2.copy(alpha = 0.78f), fontSize = 11.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(40.dp))
            }
        }

        if (lightbox in photos.indices) {
            val cur = photos[lightbox]
            val bmp = rememberParkBitmap(cur.file, 1600)
            Box(Modifier.matchParentSize().background(Color(0xF2000000)).thTap { lightbox = -1 }) {
                if (bmp != null) {
                    Image(bmp, cur.name, Modifier.fillMaxSize().padding(top = 70.dp, bottom = 100.dp, start = 12.dp, end = 12.dp), contentScale = ContentScale.Fit)
                } else {
                    Text("照片加载中…", color = Color.White, fontSize = 13.sp, modifier = Modifier.align(Alignment.Center))
                }
                Box(
                    Modifier.align(Alignment.TopEnd).padding(20.dp).size(42.dp).clip(CircleShape).background(Color(0x66FFFFFF)).thTap { lightbox = -1 },
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.Close, "关闭", tint = Color.White, modifier = Modifier.size(20.dp)) }
                Box(
                    Modifier.align(Alignment.TopStart).padding(22.dp).clip(RoundedCornerShape(12.dp)).background(Color(0x66000000)).padding(horizontal = 10.dp, vertical = 5.dp)
                ) { Text("${lightbox + 1} / ${photos.size}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                val ts = remember(cur.ts) { SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(Date(cur.ts)) }
                Text(
                    "${cur.name} · $ts",
                    color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 56.dp)
                )
                if (photos.size > 1) {
                    Box(
                        Modifier.align(Alignment.CenterStart).padding(start = 14.dp).size(40.dp).clip(CircleShape).background(Color(0x55FFFFFF))
                            .thTap { lightbox = (lightbox - 1 + photos.size) % photos.size },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.ChevronLeft, "上一张", tint = Color.White, modifier = Modifier.size(24.dp)) }
                    Box(
                        Modifier.align(Alignment.CenterEnd).padding(end = 14.dp).size(40.dp).clip(CircleShape).background(Color(0x55FFFFFF))
                            .thTap { lightbox = (lightbox + 1) % photos.size },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.ChevronRight, "下一张", tint = Color.White, modifier = Modifier.size(24.dp)) }
                }
            }
        }
    }
}

/* 所有主题首页通用的两个快捷入口：急救呼叫 / 停车拍照
   现已整合进 ThemeDockDeck 的 Dock 内置快捷栏，不再单独悬浮覆盖内容。 */

/* ============================================================
   急救呼叫：完整移植旧版 162 的自定义急救网点页
   ============================================================ */
private fun sosToneColor(tone: String): Color = when (tone) {
    "blue" -> Color(0xFF2563EB)
    "indigo" -> Color(0xFF4338CA)
    "green" -> Color(0xFF15803D)
    "red" -> Color(0xFFDC2626)
    "gold" -> Color(0xFFB45309)
    "amber" -> Color(0xFFC2700A)
    else -> Color(0xFF2563EB)
}

private fun sosIcon(icon: String): ImageVector = when (icon) {
    "i-shield" -> Icons.Default.Security
    "i-user" -> Icons.Default.Person
    "i-med" -> Icons.Default.LocalHospital
    "i-car" -> Icons.Default.DirectionsCar
    "i-wrench" -> Icons.Default.Build
    else -> Icons.Default.Phone
}

private fun sosDistKm(aLat: Double, aLng: Double, bLat: Double, bLng: Double): Double {
    val r = 6371.0
    val dLat = Math.toRadians(bLat - aLat)
    val dLng = Math.toRadians(bLng - aLng)
    val s = Math.sin(dLat / 2) * Math.sin(dLat / 2) +
        Math.cos(Math.toRadians(aLat)) * Math.cos(Math.toRadians(bLat)) *
        Math.sin(dLng / 2) * Math.sin(dLng / 2)
    return 2 * r * Math.atan2(Math.sqrt(s), Math.sqrt(1 - s))
}

private fun sosDistText(km: Double): String =
    if (km < 1.0) "${max(10, (km * 1000 / 10).roundToInt() * 10)} m" else String.format(Locale.US, "%.1f km", km)

private data class SosRow(
    val cat: SosCat, val spot: SosSpot, val subLabel: String,
    val km: Double?, val dist: String,
)

@Composable
private fun SosBadge(text: String, color: Color = Ink2) {
    Box(
        Modifier.clip(RoundedCornerShape(7.dp)).background(color.copy(alpha = 0.12f))
            .padding(horizontal = 6.dp, vertical = 1.dp)
    ) { Text(text, color = color, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold) }
}

@Composable
private fun SosSpotCard(
    row: SosRow, selected: Boolean, isFirst: Boolean, onPick: () -> Unit,
) {
    val ctx = LocalContext.current
    val sp = row.spot
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) Gold.copy(alpha = 0.12f) else Card)
            .border(1.dp, if (selected) Gold.copy(alpha = 0.55f) else CardLine, shape)
            .thTap { onPick() }.padding(13.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Box(
                Modifier.padding(top = 3.dp).size(18.dp).clip(CircleShape)
                    .border(2.dp, if (selected) Gold else Ink3, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) Box(Modifier.size(9.dp).clip(CircleShape).background(Gold))
            }
            Spacer(Modifier.width(9.dp))
            Column(Modifier.weight(1f)) {
                Text(sp.name, color = Ink, fontSize = 14.5.sp, fontWeight = FontWeight.Black, lineHeight = 18.sp)
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (sp.kind.isNotEmpty()) {
                        val kLabel = if (sp.kind == "life") "寿险" else "车险"
                        SosBadge(kLabel, if (sp.kind == "life") Color(0xFF2563EB) else Color(0xFF15803D))
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(sp.tag, color = Ink3, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (isFirst) {
                        Spacer(Modifier.width(4.dp))
                        SosBadge("最近推荐", Color(0xFFD7263D))
                    }
                }
            }
            Spacer(Modifier.width(6.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(if (row.km != null) "直线" else "距离未知", color = Ink3, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                if (row.km != null) Text(row.dist, color = if (selected) Gold else Ink2, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.height(9.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp)).background(Chip)
                .thTap { openSosMap(ctx, sp.addr, sp.lat, sp.lng, sp.name) }.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.LocationOn, null, tint = Ink3, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(sp.addr, color = Ink2, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, lineHeight = 15.sp, modifier = Modifier.weight(1f))
            Icon(Icons.Default.ChevronRight, null, tint = Ink3, modifier = Modifier.size(16.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.height(32.dp).clip(RoundedCornerShape(16.dp))
                    .background(Gold.copy(alpha = 0.15f)).border(1.dp, Gold.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                    .thTap { dialPhone(ctx, sp.tel) }.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Phone, null, tint = Gold, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(5.dp))
                Text(sp.tel, color = Gold, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.weight(1f))
            Text(if (selected) "已选地址" else "点击选择", color = if (selected) Gold else Ink3, fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
internal fun SosPageBody(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var catKey by rememberSaveable { mutableStateOf("traffic") }
    var subKey by rememberSaveable { mutableStateOf("all") }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedId by remember { mutableStateOf<String?>(null) }
    var searchSelId by remember { mutableStateOf<String?>(null) }

    val cat = SOS_CATS.firstOrNull { it.key == catKey } ?: SOS_CATS.first()
    val locRaw = HqCar.locCoord
    val car = remember(locRaw) {
        val parts = locRaw.split(",")
        if (parts.size == 2) {
            val a = parts[0].trim().toDoubleOrNull()
            val b = parts[1].trim().toDoubleOrNull()
            if (a != null && b != null && a != 0.0 && b != 0.0) a to b else null
        } else null
    }
    val locText = if (HqAccount.loggedIn) {
        val full = HqCar.locFullText
        if (full.isNotBlank() && full != "—" && full != "定位中…" && !full.contains("定位中")) "车辆位置：$full" else "正在获取车辆位置…（未定位时显示全部网点）"
    } else "未登录 · 显示全部网点"

    fun distOf(sp: SosSpot): Pair<Double?, String> {
        val c = car ?: return null to ""
        val lat = sp.lat ?: return null to ""
        val lng = sp.lng ?: return null to ""
        val km = sosDistKm(c.first, c.second, lat, lng)
        return km to sosDistText(km)
    }

    val sub = if (cat.subcats.isNotEmpty()) subKey else "all"
    val catSpots = cat.spots.filter { sp ->
        cat.subcats.isEmpty() || sub == "all" || sp.sub == sub
    }
    val rows: List<SosRow> = catSpots.map { sp ->
        val (km, dt) = distOf(sp)
        SosRow(cat, sp, cat.subcats.firstOrNull { it.key == sp.sub }?.label.orEmpty(), km, dt)
    }.sortedBy { it.km ?: 1e9 }

    val q = query.trim()
    val searchRows: List<SosRow> = remember(q, car?.first, car?.second) {
        if (q.isEmpty()) emptyList()
        else {
            val terms = q.lowercase(Locale.getDefault()).split(Regex("\\s+")).filter { it.isNotEmpty() }
            val out = ArrayList<SosRow>()
            for (c in SOS_CATS) {
                for (sp in c.spots) {
                    val sl = c.subcats.firstOrNull { it.key == sp.sub }?.label.orEmpty()
                    val kindLabel = if (sp.kind == "life") "寿险" else if (sp.kind == "auto") "车险" else ""
                    val hay = listOf(c.name, sp.name, sp.addr, sp.tel, sp.tag, sl, kindLabel).joinToString(" ").lowercase(Locale.getDefault())
                    if (terms.all { hay.contains(it) }) {
                        val (km, dt) = distOf(sp)
                        out.add(SosRow(c, sp, sl, km, dt))
                    }
                }
            }
            out.sortedBy { it.km ?: 1e9 }
        }
    }

    val selectedRow: SosRow? = if (q.isNotEmpty()) {
        searchRows.firstOrNull { it.spot.id == searchSelId } ?: searchRows.firstOrNull()
    } else {
        rows.firstOrNull { it.spot.id == selectedId } ?: rows.firstOrNull()
    }

    Box(Modifier.fillMaxSize().background(Bg0.copy(alpha = 0.92f))) {
        Column(Modifier.fillMaxSize()) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(Icons.Default.ArrowBack, Ink, onBack)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("急救呼叫", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Black, letterSpacing = (-0.5).sp)
                    Spacer(Modifier.height(3.dp))
                    GoldRule()
                }
            }
            Spacer(Modifier.height(4.dp))

            // 六大分类
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                SOS_CATS.forEach { c ->
                    val on = c.key == cat.key && q.isEmpty()
                    val tone = sosToneColor(c.tone)
                    Column(
                        Modifier.weight(1f).height(58.dp).clip(RoundedCornerShape(16.dp))
                            .background(if (on) Gold.copy(alpha = 0.9f) else Card)
                            .border(1.dp, if (on) Gold else CardLine, RoundedCornerShape(16.dp))
                            .thTap {
                                catKey = c.key
                                subKey = "all"
                                selectedId = null
                                query = ""
                                searchSelId = null
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            Modifier.size(24.dp).clip(CircleShape).background(if (on) PillOnInk.copy(alpha = 0.18f) else tone.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(sosIcon(c.icon), c.name, tint = if (on) PillOnInk else tone, modifier = Modifier.size(14.dp)) }
                        Spacer(Modifier.height(3.dp))
                        Text(c.name, color = if (on) PillOnInk else Ink2, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(9.dp))

            // 搜索框
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(40.dp).clip(RoundedCornerShape(20.dp))
                    .background(Card).border(1.dp, CardLine, RoundedCornerShape(20.dp)).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, null, tint = Ink3, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(7.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("搜索公司 / 网点 / 地址 / 电话", color = Ink3, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            searchSelId = null
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        Modifier.size(24.dp).clip(CircleShape).background(Chip).thTap { query = ""; searchSelId = null },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.Close, "清空", tint = Ink2, modifier = Modifier.size(13.dp)) }
                }
            }

            // 保险细分分类
            if (q.isEmpty() && cat.subcats.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    cat.subcats.forEach { sc ->
                        val cur = subKey.ifEmpty { "all" }
                        val on = sc.key == cur
                        val cnt = if (sc.key == "all") cat.spots.size else cat.spots.count { it.sub == sc.key }
                        Row(
                            Modifier.height(30.dp).clip(RoundedCornerShape(15.dp))
                                .background(if (on) Gold else Card)
                                .border(1.dp, if (on) Gold else CardLine, RoundedCornerShape(15.dp))
                                .thTap {
                                    subKey = sc.key
                                    selectedId = null
                                }.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(sc.label, color = if (on) PillOnInk else Ink2, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            Spacer(Modifier.width(3.dp))
                            Text("$cnt", color = if (on) PillOnInk.copy(alpha = 0.7f) else Ink3, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            // 列表内容（底部给悬浮操作栏留空间）
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, null, tint = Color(0xFFD7263D), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(locText, color = Ink2, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))

                if (q.isNotEmpty()) {
                    // 搜索结果
                    val tone = sosToneColor("blue")
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card)
                            .border(1.dp, CardLine, RoundedCornerShape(20.dp)).padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(tone.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.Search, null, tint = tone, modifier = Modifier.size(19.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("搜索“$q”", color = Ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.height(2.dp))
                            Text("共 ${searchRows.size} 个网点 · 全范围按直线距离排序", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (searchRows.isEmpty()) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card)
                                .border(1.dp, CardLine, RoundedCornerShape(20.dp)).padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("没有找到相关网点", color = Ink2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(5.dp))
                            Text("可搜索：公司名、网点名、地址、电话\n例如「平安」「大地」「医院」「0555」", color = Ink3, fontSize = 11.5.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
                        }
                    } else {
                        searchRows.forEachIndexed { i, r ->
                            val on = selectedRow?.spot?.id == r.spot.id
                            SosSpotCard(r, on, i == 0) { searchSelId = r.spot.id }
                            Spacer(Modifier.height(10.dp))
                        }
                    }
                } else {
                    // 分类视图
                    val hot = if (cat.subcats.isNotEmpty() && sub != "all") cat.hotlines[sub] ?: cat.hotline else cat.hotline
                    val subLabel = if (cat.subcats.isNotEmpty() && sub != "all") cat.subcats.firstOrNull { it.key == sub }?.label.orEmpty() else ""
                    val tone = sosToneColor(cat.tone)
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Card)
                            .border(1.dp, CardLine, RoundedCornerShape(20.dp)).padding(13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(tone.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) { Icon(sosIcon(cat.icon), cat.name, tint = tone, modifier = Modifier.size(20.dp)) }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cat.name, color = Ink, fontSize = 16.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.height(2.dp))
                            Text("${subLabel.ifEmpty { cat.sub }} · 共 ${rows.size} 处可选", color = Ink3, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(
                            Modifier.height(36.dp).clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFFF1453F), Color(0xFFC91825))))
                                .thTap { dialPhone(ctx, hot) }.padding(horizontal = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Phone, null, tint = Color.White, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(hot, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black)
                        }
                    }
                    if (cat.note.isNotEmpty()) {
                        Spacer(Modifier.height(7.dp))
                        Text(cat.note, color = Ink2.copy(alpha = 0.82f), fontSize = 10.5.sp, fontWeight = FontWeight.Medium, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("就近地址", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.weight(1f))
                        Text(if (car != null) "全范围按直线距离排序" else "全范围网点", color = Ink3, fontSize = 10.5.sp, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(8.dp))
                    rows.forEachIndexed { i, r ->
                        val on = selectedRow?.spot?.id == r.spot.id
                        SosSpotCard(r, on, i == 0) {
                            selectedId = r.spot.id
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
                Spacer(Modifier.height(96.dp))
            }
        }

        // 底部已选地址操作条
        selectedRow?.let { sel ->
            val sp = sel.spot
            CardPanel(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                radius = 24.dp
            ) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "已选地址" + if (sel.km != null) " · 直线 ${sel.dist}" else "",
                            color = Ink3, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(sp.name, color = Ink, fontSize = 13.5.sp, fontWeight = FontWeight.Black, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.width(8.dp))
                    Row(
                        Modifier.height(38.dp).clip(RoundedCornerShape(19.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFFF1453F), Color(0xFFC91825))))
                            .thTap { dialPhone(ctx, sp.tel) }.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Phone, null, tint = Color.White, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("打电话", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Spacer(Modifier.width(6.dp))
                    Row(
                        Modifier.height(38.dp).clip(RoundedCornerShape(19.dp)).background(Gold)
                            .thTap { openSosMap(ctx, sp.addr, sp.lat, sp.lng, sp.name) }.padding(horizontal = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Navigation, null, tint = PillOnInk, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("去这里", color = PillOnInk, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}