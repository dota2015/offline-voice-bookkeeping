package com.yimi.ledger.ui.theme

import com.yimi.ledger.backup.AvatarStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageObjectAvatarsTest {
    @Test
    fun defaultPresetsMatchCommonFamilyRolesAndInitialFallback() {
        assertEquals("self", UsageObjectAvatars.defaultPresetForName("自己").id)
        assertEquals("boy", UsageObjectAvatars.defaultPresetForName("儿子").id)
        assertEquals("girl", UsageObjectAvatars.defaultPresetForName("女儿").id)
        assertEquals("baby", UsageObjectAvatars.defaultPresetForName("宝宝").id)
        assertEquals("woman", UsageObjectAvatars.defaultPresetForName("妈妈").id)
        assertEquals("man", UsageObjectAvatars.defaultPresetForName("爸爸").id)
        assertEquals("elder_f", UsageObjectAvatars.defaultPresetForName("奶奶").id)
        assertEquals("elder_m", UsageObjectAvatars.defaultPresetForName("爷爷").id)
        assertEquals("family", UsageObjectAvatars.defaultPresetForName("全家").id)
        assertEquals("pet", UsageObjectAvatars.defaultPresetForName("猫咪").id)
        assertEquals(UsageObjectAvatars.PRESET_INITIAL, UsageObjectAvatars.defaultPresetForName("小王").id)
        assertEquals("小", UsageObjectAvatars.initialGlyph("小王"))
    }

    @Test
    fun explicitPresetOverridesNameDefault() {
        val chosen = AvatarStore.presetValue(UsageObjectAvatars.PRESET_INITIAL)
        assertTrue(AvatarStore.isPreset(chosen))
        assertEquals(UsageObjectAvatars.PRESET_INITIAL, AvatarStore.presetId(chosen))
        assertEquals(UsageObjectAvatars.PRESET_INITIAL, UsageObjectAvatars.resolvePreset("儿子", chosen).id)
    }

    @Test
    fun localPhotoPathIsNotTreatedAsPreset() {
        assertFalse(AvatarStore.isPreset("/data/user/0/com.yimi.ledger/files/avatars/abc.jpg"))
        assertFalse(AvatarStore.isPreset(null))
    }
}
