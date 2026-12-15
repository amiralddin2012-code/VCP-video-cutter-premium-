package com.vcp.videocutter

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Palette(val name: String, val bg: Color, val card: Color, val accent: Color)
private val palettes = listOf(
    Palette("Classic Dark Gold", Color(0xFF1E1E26), Color(0xFF2C2C34), Color(0xFFF5C518)),
    Palette("Ocean Blue", Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF38BDF8)),
    Palette("Emerald Green", Color(0xFF0F1F18), Color(0xFF1B3328), Color(0xFF10B981)),
    Palette("Royal Purple", Color(0xFF1A1025), Color(0xFF2D1B3D), Color(0xFFA855F7)),
    Palette("Crimson Red", Color(0xFF1F1115), Color(0xFF331B22), Color(0xFFEF4444)),
    Palette("Sunset Orange", Color(0xFF1C1410), Color(0xFF2E211A), Color(0xFFFB923C))
)
private data class Tool(val ar: String, val en: String, val icon: ImageVector, val group: String)
private val tools = listOf(
    Tool("لمحة", "Thumbnail", Icons.Default.PhotoCamera, "video"),
    Tool("أضف خلفية", "Add Background", Icons.Default.Layers, "video"),
    Tool("إزالة العلامة المائية", "Remove Watermark", Icons.Default.HideImage, "video"),
    Tool("عكس الفيديو", "Reverse Video", Icons.Default.SwapHoriz, "video"),
    Tool("تدوير الفيديو", "Rotate Video", Icons.Default.RotateRight, "video"),
    Tool("ضبط السرعة", "Speed Control", Icons.Default.FastForward, "video"),
    Tool("لصق الفيديو", "Glue Video", Icons.Default.CallMerge, "video"),
    Tool("صورة في صورة", "Picture in Picture", Icons.Default.PictureInPicture, "video"),
    Tool("فيديو إلى GIF", "Video to GIF", Icons.Default.Gif, "video"),
    Tool("يقطع & ضغط", "Cut & Compress", Icons.Default.ContentCut, "video"),
    Tool("اقتصاص الفيديو", "Crop Video", Icons.Default.Crop, "video"),
    Tool("تقسيم الفيديو", "Split Video", Icons.Default.VerticalSplit, "video"),
    Tool("دمج الفيديو", "Merge Video", Icons.Default.Merge, "video"),
    Tool("أبعاد متزنة", "1:1 Aspect Ratio", Icons.Default.CropSquare, "video"),
    Tool("أضف الصوت", "Add Audio", Icons.Default.MusicNote, "video"),
    Tool("ضغط الفيديو", "Compress Video", Icons.Default.Compress, "video"),
    Tool("فيديو مع تأثيرات", "Video Effects", Icons.Default.AutoAwesome, "video"),
    Tool("استخراج الصوت MP3", "Extract MP3", Icons.Default.AudioFile, "video"),
    Tool("ضغط الصور", "Compress Images", Icons.Default.Image, "image"),
    Tool("قص وتدوير الصورة", "Crop & Rotate", Icons.Default.CropRotate, "image"),
    Tool("فلاتر الصور", "Image Filters", Icons.Default.Filter, "image"),
    Tool("علامة مائية للصور", "Image Watermark", Icons.Default.BrandingWatermark, "image"),
    Tool("إزالة/تغيير الخلفية", "Change Background", Icons.Default.Wallpaper, "image"),
    Tool("دمج الصور", "Image Collage", Icons.Default.GridView, "image"),
    Tool("صور إلى فيديو / GIF", "Images to Video/GIF", Icons.Default.Movie, "image"),
    Tool("تحويل صيغ الصور", "Image Format", Icons.Default.Transform, "image"),
    Tool("استخراج إطارات من فيديو", "Extract Frames", Icons.Default.Collections, "image")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { VcpApp() } }
}

@Composable
private fun VcpApp() {
    var page by remember { mutableStateOf("home") }
    var english by remember { mutableStateOf(false) }
    var paletteIndex by remember { mutableIntStateOf(0) }
    var selectedTool by remember { mutableStateOf<Tool?>(null) }
    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    val p = palettes[paletteIndex]
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { selectedUri = it }
    CompositionLocalProvider(LocalLayoutDirection provides if (english) LayoutDirection.Ltr else LayoutDirection.Rtl) {
        MaterialTheme(colorScheme = darkColorScheme(primary=p.accent, background=p.bg, surface=p.card, onPrimary=Color(0xFF171717), onBackground=Color.White, onSurface=Color.White)) {
            Surface(Modifier.fillMaxSize(), color=p.bg) {
                when {
                    page == "settings" -> SettingsPage(english, {english=it}, paletteIndex, {paletteIndex=it}, p, {page="home"})
                    selectedTool != null -> ToolPage(selectedTool!!, english, selectedUri, {picker.launch(arrayOf("video/*","image/*"))}, {selectedTool=null}, p)
                    else -> HomePage(english, p, {page="settings"}, {selectedTool=it}, {picker.launch(arrayOf("video/*"))})
                }
            }
        }
    }
}

@Composable
private fun HomePage(en: Boolean, p: Palette, settings: () -> Unit, openTool: (Tool)->Unit, create: ()->Unit) {
    var tab by remember { mutableStateOf("video") }
    Column(Modifier.fillMaxSize().padding(horizontal=16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top=14.dp), horizontalArrangement=Arrangement.SpaceBetween, verticalAlignment=Alignment.CenterVertically) {
            IconButton(onClick=settings) { Icon(Icons.Default.Settings, null, tint=Color.White) }
            Text("VCP", color=p.accent, fontSize=26.sp, fontWeight=FontWeight.Black)
            OutlinedButton(onClick=create, colors=ButtonDefaults.outlinedButtonColors(contentColor=p.accent)) { Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(6.dp)); Text(if(en) "Output Folder" else "مجلد الإخراج") }
        }
        Spacer(Modifier.height(20.dp))
        Text("Video Cutter Premium", color=p.accent, fontSize=28.sp, fontWeight=FontWeight.ExtraBold)
        Text(if(en) "A professional video editing tool" else "أداة تحرير فيديو احترافية", color=p.accent, fontSize=16.sp)
        Spacer(Modifier.height(24.dp))
        Button(onClick=create, modifier=Modifier.fillMaxWidth().height(88.dp), shape=RoundedCornerShape(16.dp), colors=ButtonDefaults.buttonColors(containerColor=p.accent, contentColor=Color(0xFF181818))) {
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Text(if(en) "+ Create Project" else "+ إنشاء مشروع", fontSize=21.sp, fontWeight=FontWeight.Bold)
                Text(if(en) "Edit clips, add music and effects" else "حرر المقاطع وأضف إليها الموسيقى والتأثيرات")
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(if(en) "Tools" else "الأدوات", color=Color.White, fontSize=20.sp, fontWeight=FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(selected=tab=="video", onClick={tab="video"}, label={Text(if(en) "Video" else "الفيديو")})
            FilterChip(selected=tab=="image", onClick={tab="image"}, label={Text(if(en) "Images" else "الصور")})
        }
        LazyVerticalGrid(columns=GridCells.Fixed(3), modifier=Modifier.weight(1f), contentPadding=PaddingValues(vertical=8.dp), horizontalArrangement=Arrangement.spacedBy(9.dp), verticalArrangement=Arrangement.spacedBy(9.dp)) {
            items(tools.filter { it.group==tab }) { tool ->
                Column(Modifier.fillMaxWidth().height(118.dp).background(p.card, RoundedCornerShape(12.dp)).clickable { openTool(tool) }.padding(8.dp), horizontalAlignment=Alignment.CenterHorizontally, verticalArrangement=Arrangement.Center) {
                    Icon(tool.icon, null, tint=p.accent, modifier=Modifier.size(29.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(if(en) tool.en else tool.ar, color=Color.White, fontSize=12.sp, fontWeight=FontWeight.SemiBold, lineHeight=16.sp)
                }
            }
        }
    }
}

@Composable
private fun SettingsPage(en:Boolean, setEn:(Boolean)->Unit, palette:Int, setPalette:(Int)->Unit, p:Palette, back:()->Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) { IconButton(onClick=back){Icon(Icons.Default.ArrowBack,null,tint=Color.White)}; Text(if(en) "Settings" else "الإعدادات", color=p.accent, fontSize=24.sp, fontWeight=FontWeight.Bold) }
        Spacer(Modifier.height(18.dp))
        Text(if(en) "Change Theme" else "تغيير الثيم", color=Color.White, fontWeight=FontWeight.Bold)
        palettes.forEachIndexed { i, item ->
            Row(Modifier.fillMaxWidth().padding(vertical=5.dp).background(item.card,RoundedCornerShape(10.dp)).clickable { setPalette(i) }.padding(13.dp), verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.size(22.dp).background(item.accent,RoundedCornerShape(50)))
                Spacer(Modifier.width(12.dp)); Text(item.name, color=Color.White, modifier=Modifier.weight(1f))
                if(palette==i) Icon(Icons.Default.Check,null,tint=item.accent)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(if(en) "Language" else "اللغة", color=Color.White, fontWeight=FontWeight.Bold)
        Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick={setEn(false)}) { Text("العربية") }
            OutlinedButton(onClick={setEn(true)}) { Text("English") }
        }
        Spacer(Modifier.height(12.dp))
        Text(if(en) "Version 0.5.8 • Build 58" else "الإصدار 0.5.8 • البناء 58", color=Color.LightGray)
        Text(if(en) "Ads and trial offers are not included." else "لا توجد إعلانات أو عروض تجريبية.", color=Color.LightGray)
    }
}

@Composable
private fun ToolPage(tool:Tool, en:Boolean, uri:Uri?, pick:()->Unit, back:()->Unit, p:Palette) {
    Column(Modifier.fillMaxSize().padding(18.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) { IconButton(onClick=back){Icon(Icons.Default.ArrowBack,null,tint=Color.White)}; Text(if(en) tool.en else tool.ar, color=p.accent, fontSize=21.sp, fontWeight=FontWeight.Bold) }
        Spacer(Modifier.height(24.dp))
        Text(if(en) "Choose a media file" else "اختر ملف وسائط", color=Color.White, fontSize=18.sp)
        Spacer(Modifier.height(12.dp))
        Button(onClick=pick, colors=ButtonDefaults.buttonColors(containerColor=p.accent, contentColor=Color.Black)) { Icon(Icons.Default.FolderOpen,null); Text(if(en) "Select file" else "اختيار ملف") }
        uri?.let { Text(if(en) "Selected: $it" else "الملف المحدد: $it", color=Color.LightGray) }
        Spacer(Modifier.height(18.dp))
        Text(if(en) "This screen is the editor entry point. Export processing is enabled only for operations with a verified native engine." else "هذه شاشة الدخول إلى المحرر. ستُفعّل المعالجة والتصدير لكل أداة بعد ربط محركها الأصلي واختباره.", color=Color.LightGray)
    }
}
