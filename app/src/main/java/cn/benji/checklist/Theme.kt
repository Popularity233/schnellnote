package cn.benji.checklist

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsBike
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.unit.*
import kotlin.math.*

@Immutable
data class Style(
    val ink:Color,val sub:Color,val bg:Color,val tile:Color,val well:Color,val line:Color,
    val accent:Color,val onAccent:Color,val feature:Color,val featureEnd:Color,
    val featureInk:Color,val band:Color,val dark:Boolean,val radius:Dp,val size:TextUnit,val family:FontFamily
)
val LocalStyle=staticCompositionLocalOf<Style> { error("Missing checklist theme") }
private val song = FontFamily(Font(R.font.song))
private val kai = FontFamily(Font(R.font.wenkai))
fun fontFor(i:Int)=when(i) { 1->song; 2->kai; 3->FontFamily.Monospace;else->FontFamily.SansSerif }
private fun parseHex(s:String)=runCatching { Color(android.graphics.Color.parseColor("#"+s.removePrefix("#"))) }.getOrDefault(Color(0xFF147D87))
private fun rgbMix(a:Color,b:Color,f:Float)=Color(a.red*(1-f)+b.red*f,a.green*(1-f)+b.green*f,a.blue*(1-f)+b.blue*f)
private fun foreground(bg:Color)=if(bg.luminance()>.179f) Color.Black else Color.White
private fun legible(color:Color,bg:Color):Color {
    val c=bg.luminance()+.05f
    for (i in 0..20){
        val step=lerp(color,foreground(bg),i/20f)
        val v=step.luminance()+.05f
        if(max(v,c)/min(v,c)>=4.5f) return step
    }
    return foreground(bg)
}
private fun style(p:Prefs,dark:Boolean):Style {
    fun mode(day:Long,night:Long)=Color(if(dark)night else day)
    val ink=mode(0xff111111,0xfff6f6f6)
    val c=when(p.tone) {1->Color(0xfff56626);2->Color(0xff3874ee);3->Color(0xff138563)
        4->Color(0xff8855d8);5->parseHex(p.primary);else->ink}
    val tint=if(p.tone==5)parseHex(p.tint) else c
    fun paint(a:Color,b:Color,f:Float)=if(p.tone==0)a else rgbMix(a,b,f)
    val bg=paint(mode(0xfff2f2f2,0xff000000),tint,if(p.tone==5).14f else .062f)
    val tile=paint(mode(0xffffffff,0xff1a1a1a),tint,if(dark).082f else .014f)
    val well=paint(mode(0xffefefef,0xff2b2b2b),tint,.092f)
    val feature=paint(mode(0xff111111,0xff333333),c,.265f)
    val end=paint(mode(0xff242424,0xff272727),c,.32f)
    val accent=legible(c,if(dark)well else bg)
    return Style(ink,mode(0xff606060,0xffbebebe),bg,tile,well,paint(mode(0xffdddddd,0xff3b3b3b),tint,.14f),
        accent,foreground(accent),feature,end,if(p.tone==0)Color.White else legible(c,end),
        paint(mode(0xff111111,0xff202020),tint,.15f),dark,p.radius.dp,p.size.sp,fontFor(p.font))
}
@Composable
fun ChecklistTheme(p:Prefs,content:@Composable ()->Unit){
    val system=isSystemInDarkTheme()
    val s=remember(p,system) { style(p,if(p.mode==0)system else p.mode==2) }
    val scheme=if(s.dark)darkColorScheme() else lightColorScheme()
    val typ=remember(s.family){
        val t=Typography()
        t.copy(bodyLarge=t.bodyLarge.copy(fontFamily=s.family),bodyMedium=t.bodyMedium.copy(fontFamily=s.family),
            bodySmall=t.bodySmall.copy(fontFamily=s.family),labelLarge=t.labelLarge.copy(fontFamily=s.family),
            titleLarge=t.titleLarge.copy(fontFamily=s.family),titleMedium=t.titleMedium.copy(fontFamily=s.family),
            titleSmall=t.titleSmall.copy(fontFamily=s.family),headlineSmall=t.headlineSmall.copy(fontFamily=s.family))
    }
    val colors=scheme.copy(primary=s.accent,onPrimary=s.onAccent,secondary=s.accent,onSecondary=s.onAccent,
        primaryContainer=s.well,onPrimaryContainer=s.ink,secondaryContainer=s.well,onSecondaryContainer=s.ink,
        surface=s.tile,surfaceContainerHigh=s.tile,surfaceVariant=s.well,surfaceTint=s.tile,
        onSurface=s.ink,onSurfaceVariant=s.sub,outline=s.sub,background=s.bg,onBackground=s.ink)
    CompositionLocalProvider(LocalStyle provides s){ MaterialTheme(colors,typography=typ,content=content) }
}
@Composable
fun NoteIcon(key:String,modifier:Modifier=Modifier,tint:Color=LocalContentColor.current){
    val icon=when(key){
        "bike"->Icons.AutoMirrored.Outlined.DirectionsBike
        "bag"->Icons.Outlined.ShoppingBag
        "tent"->Icons.Outlined.Landscape
        "camera"->Icons.Outlined.PhotoCamera
        "case"->Icons.Outlined.WorkOutline
        "plant"->Icons.Outlined.Spa
        else->Icons.AutoMirrored.Outlined.Assignment
    }
    Icon(icon,null,modifier,tint)
}
