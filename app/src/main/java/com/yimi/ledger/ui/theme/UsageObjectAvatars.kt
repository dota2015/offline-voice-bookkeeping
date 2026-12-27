package com.yimi.ledger.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Elderly
import androidx.compose.material.icons.outlined.ElderlyWoman
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Face3
import androidx.compose.material.icons.outlined.Face4
import androidx.compose.material.icons.outlined.Face6
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.yimi.ledger.backup.AvatarStore
import java.io.File
import kotlin.math.abs

data class AvatarPreset(
    val id: String,
    val label: String,
    val icon: ImageVector?,
    val tint: Color,
    val bg: Color,
)

object UsageObjectAvatars {
    const val PRESET_INITIAL = "initial"

    private val INITIAL_COLORS: List<Pair<Color, Color>> = listOf(
        Color(0xFFD86C4F) to Color(0xFFFFE4D9),
        Color(0xFF3E7CB1) to Color(0xFFDDEEFB),
        Color(0xFFE06377) to Color(0xFFFFE0E6),
        Color(0xFFD97706) to Color(0xFFFFE8C8),
        Color(0xFF4F7D59) to Color(0xFFDFEFE2),
        Color(0xFF4A8C7D) to Color(0xFFDBF0EA),
        Color(0xFFB47452) to Color(0xFFF6E4D7),
        Color(0xFF7C5EA8) to Color(0xFFECE4F8),
    )

    val PRESETS: List<AvatarPreset> = listOf(
        AvatarPreset(PRESET_INITIAL, "首字", null, Color(0xFFD86C4F), Color(0xFFFFE4D9)),
        AvatarPreset("self", "自己", Icons.Outlined.Face, Color(0xFFD86C4F), Color(0xFFFFE4D9)),
        AvatarPreset("boy", "男孩", Icons.Outlined.Face6, Color(0xFF3E7CB1), Color(0xFFDDEEFB)),
        AvatarPreset("girl", "女孩", Icons.Outlined.Face3, Color(0xFFE06377), Color(0xFFFFE0E6)),
        AvatarPreset("baby", "宝宝", Icons.Outlined.ChildCare, Color(0xFFE08E2B), Color(0xFFFFEBC7)),
        AvatarPreset("woman", "女士", Icons.Outlined.Face4, Color(0xFFC96880), Color(0xFFFCE0E8)),
        AvatarPreset("man", "男士", Icons.Outlined.Person, Color(0xFF4F7D59), Color(0xFFDFEFE2)),
        AvatarPreset("elder_f", "奶奶", Icons.Outlined.ElderlyWoman, Color(0xFFB47452), Color(0xFFF6E4D7)),
        AvatarPreset("elder_m", "爷爷", Icons.Outlined.Elderly, Color(0xFF6A7F56), Color(0xFFE4EEDB)),
        AvatarPreset("family", "家人", Icons.Outlined.FamilyRestroom, Color(0xFFD97706), Color(0xFFFFE8C8)),
        AvatarPreset("friends", "伙伴", Icons.Outlined.Groups, Color(0xFF4A8C7D), Color(0xFFDBF0EA)),
        AvatarPreset("pet", "宠物", Icons.Outlined.Pets, Color(0xFFA67848), Color(0xFFF5E6D3)),
    )

    private val byId = PRESETS.associateBy { it.id }

    fun presetById(id: String?): AvatarPreset? = id?.let { byId[it] }

    fun initialGlyph(name: String): String =
        name.trim().firstOrNull()?.toString() ?: "自"

    fun initialPaletteFor(name: String): Pair<Color, Color> {
        val clean = name.trim().ifEmpty { "自己" }
        return INITIAL_COLORS[abs(clean.hashCode()) % INITIAL_COLORS.size]
    }

    /**
     * Automatically matches common family/social roles to a built-in role icon,
     * and falls back to the soft-colored circular first-character avatar for arbitrary custom names.
     */
    fun defaultPresetForName(name: String): AvatarPreset {
        val clean = name.trim()
        val id = when {
            clean.isEmpty() || clean in setOf("自己", "我", "本人") -> "self"
            listOf("儿子", "男孩", "小男孩", "男宝", "孙子", "外孙").any { clean.contains(it) } -> "boy"
            listOf("女儿", "女孩", "小女孩", "女宝", "孙女", "外孙女").any { clean.contains(it) } -> "girl"
            listOf("宝宝", "孩子", "小孩", "娃", "宝贝").any { clean.contains(it) } -> "baby"
            listOf("奶奶", "外婆", "姥姥").any { clean.contains(it) } -> "elder_f"
            listOf("爷爷", "外公", "姥爷").any { clean.contains(it) } -> "elder_m"
            listOf("妈妈", "妈", "老婆", "妻子", "媳妇", "阿姨", "姐姐", "妹妹", "闺蜜").any { clean.contains(it) } -> "woman"
            listOf("爸爸", "爸", "老公", "丈夫", "叔叔", "哥哥", "弟弟").any { clean.contains(it) } -> "man"
            listOf("家人", "全家", "父母", "爸妈", "家里").any { clean.contains(it) } -> "family"
            listOf("朋友", "同事", "同学", "伙伴").any { clean.contains(it) } -> "friends"
            listOf("宠物", "猫", "狗", "毛孩").any { clean.contains(it) } -> "pet"
            else -> PRESET_INITIAL
        }
        return byId.getValue(id)
    }

    fun resolvePreset(name: String, avatarPath: String?): AvatarPreset {
        val id = AvatarStore.presetId(avatarPath)
        return presetById(id) ?: defaultPresetForName(name)
    }
}

@Composable
fun UsageObjectAvatar(
    name: String,
    avatarPath: String?,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier,
) {
    val photoPath = remember(avatarPath) {
        avatarPath?.takeIf { it.isNotBlank() && !AvatarStore.isPreset(it) }
    }
    val bitmap = remember(photoPath) {
        if (photoPath == null) {
            null
        } else {
            val file = File(photoPath)
            if (file.exists() && file.length() > 0L) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap() }.getOrNull()
            } else {
                null
            }
        }
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = name,
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape),
        )
    } else {
        val preset = remember(name, avatarPath) { UsageObjectAvatars.resolvePreset(name, avatarPath) }
        val icon = preset.icon
        if (icon != null) {
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(preset.bg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = name,
                    tint = preset.tint,
                    modifier = Modifier.size(size * 0.56f),
                )
            }
        } else {
            val (tint, bg) = remember(name) { UsageObjectAvatars.initialPaletteFor(name) }
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(bg),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = UsageObjectAvatars.initialGlyph(name),
                    color = tint,
                    fontSize = (size.value * 0.44f).sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
