package com.acp.snakemath.core.ui.theme

/**
 * The colours of the five boards after GRASS, from `scene.js` of the shop design (DD-062). GRASS keeps its own
 * in [GrassTokens]. Trail colours carry no alpha: each layer has its own.
 */
object BoardTokens {
    object Snow {
        const val FRAME = 0xFF9CCBEA.toInt()
        const val FRAME_HIGHLIGHT = 0xFFB4D9F1.toInt()
        const val GROUND = 0xFFD5E4F1.toInt()
        val blots = intArrayOf(0xCCF4FAFF.toInt(), 0xCCBFD5E8.toInt())
        const val FLAKE = 0xFFFFFFFF.toInt()
        const val FLAKE_SHADE = 0xFFB4CCE2.toInt()
        const val TWIG = 0xFF8FA9BF.toInt()
        const val DRIFT = 0xFFF6FBFF.toInt()
        const val TRAIL_RIM = 0xFFFFFF
        const val TRAIL_GROOVE = 0x8FAECB
        const val TRAIL_FLOOR = 0xB3CADF
        const val TRAIL_LINE = 0x7F9FBE
        const val DENT_RIM = 0xFFFFFFFF.toInt()
        const val DENT = 0xFF8FAECB.toInt()
        const val DENT_FLOOR = 0xFFA9C2D9.toInt()
        const val CRUMB = 0xFFFFFF
    }

    object Desert {
        const val FRAME = 0xFFF0B95A.toInt()
        const val FRAME_HIGHLIGHT = 0xFFF5C97A.toInt()
        const val GROUND = 0xFFD8A860.toInt()
        val blots = intArrayOf(0xAAE6BD7B.toInt(), 0xAAC6924A.toInt())
        val ripples = intArrayOf(0x99EBC88D.toInt(), 0x88C3914B.toInt())
        const val PEBBLE = 0xFFA87838.toInt()
        const val PEBBLE_TOP = 0xFFC79A5C.toInt()
        const val TRAIL_RIM = 0xF0D09A
        const val TRAIL_GROOVE = 0xA87434
        const val TRAIL_FLOOR = 0xC08C48
        const val DENT_RIM = 0xFFF0D09A.toInt()
        const val DENT = 0xFFA87434.toInt()
        const val DENT_FLOOR = 0xFFB98444.toInt()
        const val CRUMB = 0xEFCB90
    }

    object Night {
        const val FRAME = 0xFF7C7FDB.toInt()
        const val FRAME_HIGHLIGHT = 0xFF9598E6.toInt()
        const val GROUND = 0xFF141845.toInt()
        val blots = intArrayOf(0xBB232A6B.toInt(), 0xBB0D1033.toInt())
        val blades = intArrayOf(0xFF212968.toInt(), 0xFF28317A.toInt(), 0xFF1C2359.toInt())
        const val PRESSED = 0xFF4A57B8.toInt()
        const val TRAIL_GLOW = 0x5E7BFF
        const val TRAIL_LIGHT = 0x8FB4FF
        const val TRAIL_LINE = 0xD8E6FF
        const val DENT_GLOW = 0x335E7BFF
        const val DENT = 0x990A0D2B.toInt()
        const val FIREFLY = 0xFFEC8C
    }

    object Candy {
        const val FRAME = 0xFFF28AB8.toInt()
        const val FRAME_HIGHLIGHT = 0xFFF6A3C8.toInt()
        const val GROUND = 0xFF4B2A1C.toInt()
        val blots = intArrayOf(0xAA5E3625.toInt(), 0xAA3B1F14.toInt())
        val sprinkles = intArrayOf(0x88F28AB8.toInt(), 0x888FD9F2.toInt(), 0x88F7D548.toInt(),
            0x88A6DA24.toInt(), 0x88FFFFFF.toInt())
        const val TRAIL_EDGE = 0xD9568F
        const val TRAIL = 0xF9A3C8
        const val TRAIL_SHINE = 0xFFD0E3
        const val DENT_RIM = 0xFF6E4431.toInt()
        const val DENT = 0xFF351B11.toInt()
    }

    object Stone {
        const val FRAME = 0xFF9AA9B3.toInt()
        const val FRAME_HIGHLIGHT = 0xFFB1BDC5.toInt()
        const val GROUND = 0xFF4C555C.toInt()
        val blots = intArrayOf(0xBB5D676F.toInt(), 0xBB3E464C.toInt())
        const val STONE_SHADOW = 0xFF363D42.toInt()
        val stones = intArrayOf(0xFF6B767E.toInt(), 0xFF76828A.toInt(), 0xFF616B73.toInt())
        const val MOSS = 0x665D8A4A
        const val TRAIL = 0x262D33
        const val TRAIL_LINE = 0xA9C4D4
        const val DENT = 0x99262D33.toInt()
    }
}
