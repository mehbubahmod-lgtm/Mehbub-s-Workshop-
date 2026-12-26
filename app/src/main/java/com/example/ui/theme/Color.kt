package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================================
// CRISP PURE-WHITE FROSTED GLASS DESIGN SYSTEM
// Light Mode: Pure #FFFFFF canvas with slightly tinted frosted glass cards
// (rgba(255,255,255,0.82..0.90)), subtle 1px rgba(15,23,42,0.08) borders,
// inset white top highlight (0.95), very light ambient shadows (0.05),
// and crisp #0F172A primary / #475569 secondary dark text.
// Dark Mode: Deep obsidian slate with subtle dim aurora-indigo glass depth.
// Zero green in UI chrome (original fixed app logo stays unchanged across themes).
// ============================================================================

// Core Slate Indigo Ink & Neutral Ramp
val MonoEmerald10 = Color(0xFFFFFFFF)   // Pure White
val MonoEmerald25 = Color(0xFFFFFFFF)   // Pure White Canvas (Light)
val MonoEmerald50 = Color(0xFFF8FAFC)   // Crisp Light Ink / Subtle Cool Frost Tint
val MonoEmerald100 = Color(0xFFF1F5F9)  // Soft Frosted Sunken Surface
val MonoEmerald200 = Color(0x140F172A)  // Subtle Soft-Gray Border rgba(15, 23, 42, 0.08)
val MonoEmerald300 = Color(0xFF94A3B8)  // Soft Shadow Base / Dark Muted Ink
val MonoEmerald400 = Color(0xFF64748B)  // Mid Slate
val MonoEmerald500 = Color(0xFF475569)  // Crisp Secondary Labels (Light #475569)
val MonoEmerald600 = Color(0xFF334155)  // Deep Slate Surface
val MonoEmerald700 = Color(0xFF0F172A)  // Crisp High-Contrast Primary Ink (#0F172A)
val MonoEmerald800 = Color(0xFF1A2438)  // Elevated Dark Glass Surface
val MonoEmerald850 = Color(0xD9121B2E)  // Featured Frosted Dark Panel
val MonoEmerald900 = Color(0xFF0F172A)  // Night Surface (Dark)
val MonoEmerald950 = Color(0xFF050A18)  // Deepest Night Canvas (Dark)
val MonoEmeraldInk = Color(0xFF0F172A)
val MonoEmeraldMuted = Color(0xFF475569)

// Frosted Glass & Ambient Accents (zero green)
val IridescentSkyGlow = Color(0xFFF1F5F9)       // Soft frost neutral tint
val IridescentAquaStart = Color(0xFF52D1DC)     // Translucent aqua wave start
val IridescentAquaEnd = Color(0xFF6FB8FA)       // Soft cerulean wave end
val IridescentAquaGlow = Color(0xFF8BE3EA)      // Luminous wave halo
val IridescentLavenderGlow = Color(0xFFF1F5F9)  // Whisper neutral frost
val IridescentBlushGlow = Color(0xFFF8FAFC)     // Soft pearl frost haze
val IridescentIcePill = Color(0xFFF1F5F9)       // Active nav / chip soft frosted pill
val IridescentWaveTrack = Color(0xFFE2E8F0)     // Subtle sunken progress track

// ----------------------------------------------------------------------------
// 1. LIGHT THEME — PURE WHITE & CRISP FROSTED GLASS (Default)
// ----------------------------------------------------------------------------
val LightPrimary = Color(0xFF0F172A)
val LightOnPrimary = Color(0xFFFFFFFF)
val LightPrimaryContainer = Color(0xFFE8EEF6)
val LightOnPrimaryContainer = Color(0xFF0F172A)

val LightSecondary = Color(0xFF475569)
val LightOnSecondary = Color(0xFFFFFFFF)
val LightSecondaryContainer = Color(0xFFEBF0F7)
val LightOnSecondaryContainer = Color(0xFF0F172A)

val LightTertiary = Color(0xFF2B6CB0)
val LightOnTertiary = Color(0xFFFFFFFF)
val LightTertiaryContainer = Color(0xFFE3EEFA)
val LightOnTertiaryContainer = Color(0xFF0F172A)

val LightBackground = Color(0xFFFFFFFF)         // Pure White #FFFFFF
val LightOnBackground = Color(0xFF0F172A)       // Crisp Primary Ink #0F172A
val LightSurface = Color(0xF0F8FAFC)            // Frosted Cool-White Surface
val LightOnSurface = Color(0xFF0F172A)          // Crisp Primary Ink #0F172A
val LightSurfaceVariant = Color(0xFFEFF4FA)     // Distinct Frosted Tint
val LightOnSurfaceVariant = Color(0xFF475569)   // Crisp Secondary Ink #475569
val LightSurfaceContainerLowest = Color(0xF5FFFFFF)
val LightSurfaceContainerLow = Color(0xEBF4F7FB)
val LightSurfaceContainer = Color(0xECF7F9FC)       // Visible Frosted Widget Card
val LightSurfaceContainerHigh = Color(0xF2EEF2F8)   // Inner Tile Frosted Tint
val LightSurfaceContainerHighest = Color(0xFFE6ECF5)
val LightOutline = Color(0x240F172A)            // 1px solid rgba(15, 23, 42, 0.14)
val LightOutlineVariant = Color(0x1C0F172A)     // 1px solid rgba(15, 23, 42, 0.11)

val LightError = Color(0xFF334155)
val LightOnError = Color(0xFFFFFFFF)
val LightErrorContainer = Color(0xFFF1F5F9)
val LightOnErrorContainer = Color(0xFF0F172A)

// Dedicated Frosted Glass Tokens for Light Theme
val LightGlassHeroPanel = Color(0xF0F7F9FC)     // Visible frosted panel on #FFFFFF
val LightGlassHeroBorder = Color(0x240F172A)    // rgba(15,23,42,0.14)
val LightGlassHeroInnerTile = Color(0xF2EDF2F8) // Distinct inner tile tint
val LightGlassHeroInnerTileSubtle = Color(0xEBF4F7FB)
val LightGlassNavSurface = Color(0xF5F8FAFC)    // Crisp frosted bottom bar
val LightGlassBorderPrimary = Color(0x240F172A) // rgba(15,23,42,0.14)
val LightGlassBorderSlate = Color(0x330F172A)   // rgba(15,23,42,0.20) highlighted
val LightAmbientShadowColor = Color(0x170F172A) // rgba(15,23,42,0.09)
val LiquidPastelStart = Color(0xFFF4F7FB)
val LiquidPastelEnd = Color(0xFFEDF2F8)

// ----------------------------------------------------------------------------
// 2. DARK THEME — OBSIDIAN FROSTED GLASS
// ----------------------------------------------------------------------------
val DarkPrimary = Color(0xFFE2E8F0)
val DarkOnPrimary = Color(0xFF0F172A)
val DarkPrimaryContainer = Color(0xFF1E293B)
val DarkOnPrimaryContainer = Color(0xFFF8FAFC)

val DarkSecondary = Color(0xFF94A3B8)
val DarkOnSecondary = Color(0xFF0F172A)
val DarkSecondaryContainer = Color(0xFF1E293B)
val DarkOnSecondaryContainer = Color(0xFFE2E8F0)

val DarkTertiary = Color(0xFF60A5FA)
val DarkOnTertiary = Color(0xFF081224)
val DarkTertiaryContainer = Color(0xFF17253B)
val DarkOnTertiaryContainer = Color(0xFFDBEAFE)

val DarkBackground = Color(0xFF050A18)
val DarkOnBackground = Color(0xFFF1F5F9)
val DarkSurface = Color(0xCC111A2E)
val DarkOnSurface = Color(0xFFF1F5F9)
val DarkSurfaceVariant = Color(0xFF1B263B)
val DarkOnSurfaceVariant = Color(0xFF94A3B8)
val DarkSurfaceContainerLowest = Color(0xFF050A18)
val DarkSurfaceContainerLow = Color(0xCC0D1526)
val DarkSurfaceContainer = Color(0xCC111A2E)
val DarkSurfaceContainerHigh = Color(0xD6162138)
val DarkSurfaceContainerHighest = Color(0xFF1E293B)
val DarkOutline = Color(0xFF2D3C54)
val DarkOutlineVariant = Color(0xFF1E2A3F)

val DarkError = Color(0xFFCBD5E1)
val DarkOnError = Color(0xFF0F172A)
val DarkErrorContainer = Color(0xFF1E293B)
val DarkOnErrorContainer = Color(0xFFF8FAFC)

// ----------------------------------------------------------------------------
// 3. COMPATIBILITY TOKENS (Shared Frosted Surface Helpers)
// ----------------------------------------------------------------------------
val LiquidCanvasSolid = Color(0xFFFFFFFF)
val LiquidPrimary = Color(0xFF0F172A)
val LiquidOnPrimary = Color(0xFFFFFFFF)
val LiquidPrimaryContainer = Color(0xFFF1F5F9)
val LiquidOnPrimaryContainer = Color(0xFF0F172A)
val LiquidSecondary = Color(0xFF475569)
val LiquidOnSecondary = Color(0xFFFFFFFF)
val LiquidSecondaryContainer = Color(0xE0F1F5F9)
val LiquidOnSecondaryContainer = Color(0xFF0F172A)
val LiquidTertiary = Color(0xFF475569)
val LiquidOnTertiary = Color(0xFFFFFFFF)
val LiquidTertiaryContainer = Color(0xFFE8F1FB)
val LiquidOnTertiaryContainer = Color(0xFF0F172A)
val LiquidGlassSurface = Color(0xDBFFFFFF)
val LiquidGlassSurfaceLow = Color(0xD1F8FAFC)
val LiquidGlassSurfaceHigh = Color(0xE6FFFFFF)
val LiquidSurfaceLowest = Color(0xE6FFFFFF)
val LiquidGlassBorder = Color(0x1F0F172A)
val LiquidGlassBorderSoft = Color(0x140F172A)
val LiquidOnSurface = Color(0xFF0F172A)
val LiquidMuted = Color(0xFF475569)
val LiquidOutline = Color(0x140F172A)
val LiquidError = Color(0xFF334155)
val LiquidHeroPanel = Color(0xE0FFFFFF)
val LiquidHeroBorder = Color(0x140F172A)
val LiquidHeroInnerTile = Color(0xDBF8FAFC)
val LiquidHeroInnerTileSubtle = Color(0xD1F8FAFC)
val LiquidNavSurface = Color(0xE6FFFFFF)

// ----------------------------------------------------------------------------
// FROSTED NOTE SHADE PALETTE (6 Soft Pearl-Slate Glass Shades)
// ----------------------------------------------------------------------------
val NoteTintIvoryLight = Color(0xE0FFFFFF)
val NoteTintMintLight = Color(0xDCF2F8FE)
val NoteTintAmberLight = Color(0xDCF6F3FC)
val NoteTintSkyLight = Color(0xDCE6F1FB)
val NoteTintLavenderLight = Color(0xDCECE6F8)
val NoteTintRoseLight = Color(0xDCF7EBF2)

val NoteTintIvoryDark = Color(0xFF0F172A)
val NoteTintMintDark = Color(0xFF131E33)
val NoteTintAmberDark = Color(0xFF18243A)
val NoteTintSkyDark = Color(0xFF1B2B45)
val NoteTintLavenderDark = Color(0xFF232B47)
val NoteTintRoseDark = Color(0xFF2E263B)

val NoteTintIvoryLiquid = Color(0xE0FFFFFF)
val NoteTintMintLiquid = Color(0xDCF2F8FE)
val NoteTintAmberLiquid = Color(0xDCF6F3FC)
val NoteTintSkyLiquid = Color(0xDCE6F1FB)
val NoteTintLavenderLiquid = Color(0xDCECE6F8)
val NoteTintRoseLiquid = Color(0xDCF7EBF2)

val ScanBeamGlow = Color(0xFF6FB8FA)

// ----------------------------------------------------------------------------
// 3D FROSTED GLASS & SOFT ELEVATION TOKENS
// ----------------------------------------------------------------------------
val LightNeumorphicHighlight = Color(0xF2FFFFFF) // rgba(255, 255, 255, 0.95)
val LightNeumorphicShadow = Color(0xFF0F172A)

val DarkNeumorphicHighlight = Color(0xFF334155)
val DarkNeumorphicShadow = Color(0xFF020617)

val LiquidNeumorphicHighlight = Color(0xF2FFFFFF)
val LiquidNeumorphicShadow = Color(0xFF0F172A)

val LightGlassFrostedRim = Color(0xF2FFFFFF) // inset 0 1px 0 rgba(255, 255, 255, 0.95)
val DarkGlassFrostedRim = Color(0xFF475569)
val LiquidGlassFrostedRim = Color(0xF2FFFFFF)
val HeroFrostedRim = Color(0xF2FFFFFF)

// ----------------------------------------------------------------------------
// SOLID FOLDER COLOR PALETTE (Shared by parent folders & all descendant subfolders)
// ----------------------------------------------------------------------------
val FolderColorTeal = Color(0xFF0A6952)
val FolderColorBlue = Color(0xFF1E5B9A)
val FolderColorIndigo = Color(0xFF47499E)
val FolderColorPlum = Color(0xFF7A3B7A)
val FolderColorCoral = Color(0xFFB34343)
val FolderColorAmber = Color(0xFFB87414)
val FolderColorOlive = Color(0xFF537524)
val FolderColorSlate = Color(0xFF475569)
