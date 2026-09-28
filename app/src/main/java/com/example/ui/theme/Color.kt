package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================================
// Professional & Minimal Material 3 Color Tokens
// Designed for a crisp, focused, executive productivity aesthetic.
// ============================================================================

// --- Brand & Primary: Precision Executive Blue ---
val BrandPrimaryLight = Color(0xFF1E40AF)         // Deep refined sapphire
val BrandOnPrimaryLight = Color(0xFFFFFFFF)
val BrandPrimaryContainerLight = Color(0xFFEFF6FF) // Crisp ice-blue container
val BrandOnPrimaryContainerLight = Color(0xFF1E3A8A)

val BrandPrimaryDark = Color(0xFF60A5FA)          // Luminous azure
val BrandOnPrimaryDark = Color(0xFF0F172A)
val BrandPrimaryContainerDark = Color(0xFF1E3A8A) // Subdued deep navy container
val BrandOnPrimaryContainerDark = Color(0xFFDBEAFE)

// --- Secondary: Balanced Slate Teal ---
val BrandSecondaryLight = Color(0xFF0D9488)       // Sophisticated teal
val BrandOnSecondaryLight = Color(0xFFFFFFFF)
val BrandSecondaryContainerLight = Color(0xFFCCFBF1)
val BrandOnSecondaryContainerLight = Color(0xFF115E59)

val BrandSecondaryDark = Color(0xFF2DD4BF)        // Radiant seafoam
val BrandOnSecondaryDark = Color(0xFF042F2E)
val BrandSecondaryContainerDark = Color(0xFF134E4A)
val BrandOnSecondaryContainerDark = Color(0xFF99F6E4)

// --- Tertiary: Refined Violet Accent ---
val BrandTertiaryLight = Color(0xFF7C3AED)        // Subtle purple accent
val BrandOnTertiaryLight = Color(0xFFFFFFFF)
val BrandTertiaryContainerLight = Color(0xFFF3E8FF)
val BrandOnTertiaryContainerLight = Color(0xFF581C87)

val BrandTertiaryDark = Color(0xFFA78BFA)         // Muted lavender
val BrandOnTertiaryDark = Color(0xFF2E1065)
val BrandTertiaryContainerDark = Color(0xFF4C1D95)
val BrandOnTertiaryContainerDark = Color(0xFFEDE9FE)

// --- Neutral Surfaces: Slate Minimalist (Light) ---
val MinimalBackgroundLight = Color(0xFFF8FAFC)     // Slate 50: Anti-glare soft background
val MinimalOnBackgroundLight = Color(0xFF0F172A)   // Slate 900: High-contrast text
val MinimalSurfaceLight = Color(0xFFFFFFFF)        // Pure white elevated cards
val MinimalOnSurfaceLight = Color(0xFF0F172A)
val MinimalSurfaceVariantLight = Color(0xFFF1F5F9) // Slate 100: Input & chip fields
val MinimalOnSurfaceVariantLight = Color(0xFF475569) // Slate 600: Secondary text / icons
val MinimalSurfaceDimLight = Color(0xFFE2E8F0)
val MinimalSurfaceBrightLight = Color(0xFFFFFFFF)
val MinimalSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val MinimalSurfaceContainerLowLight = Color(0xFFF8FAFC)
val MinimalSurfaceContainerLight = Color(0xFFF1F5F9)
val MinimalSurfaceContainerHighLight = Color(0xFFE2E8F0)
val MinimalSurfaceContainerHighestLight = Color(0xFFCBD5E1)
val MinimalOutlineLight = Color(0xFFCBD5E1)        // Slate 300: Clean card borders
val MinimalOutlineVariantLight = Color(0xFFE2E8F0) // Slate 200: Hairline dividers
val MinimalInverseSurfaceLight = Color(0xFF1E293B)
val MinimalInverseOnSurfaceLight = Color(0xFFF8FAFC)

// --- Neutral Surfaces: Obsidian Slate (Dark) ---
val MinimalBackgroundDark = Color(0xFF0B0F19)      // Midnight obsidian
val MinimalOnBackgroundDark = Color(0xFFF8FAFC)    // Slate 50: High-contrast reading
val MinimalSurfaceDark = Color(0xFF131D31)         // Elevated slate cards
val MinimalOnSurfaceDark = Color(0xFFF8FAFC)
val MinimalSurfaceVariantDark = Color(0xFF1E293B)  // Slate 800: Inputs & pill chips
val MinimalOnSurfaceVariantDark = Color(0xFF94A3B8) // Slate 400: Muted secondary text
val MinimalSurfaceDimDark = Color(0xFF070A12)
val MinimalSurfaceBrightDark = Color(0xFF1E293B)
val MinimalSurfaceContainerLowestDark = Color(0xFF070A10)
val MinimalSurfaceContainerLowDark = Color(0xFF0D1424)
val MinimalSurfaceContainerDark = Color(0xFF131D31)
val MinimalSurfaceContainerHighDark = Color(0xFF1E293B)
val MinimalSurfaceContainerHighestDark = Color(0xFF28354A)
val MinimalOutlineDark = Color(0xFF334155)         // Slate 700: Card borders
val MinimalOutlineVariantDark = Color(0xFF1E293B)  // Slate 800: Hairline dividers
val MinimalInverseSurfaceDark = Color(0xFFF1F5F9)
val MinimalInverseOnSurfaceDark = Color(0xFF0F172A)

// --- Error & Destructive: Clean Crimson ---
val MinimalErrorLight = Color(0xFFDC2626)
val MinimalOnErrorLight = Color(0xFFFFFFFF)
val MinimalErrorContainerLight = Color(0xFFFEF2F2)
val MinimalOnErrorContainerLight = Color(0xFF991B1B)

val MinimalErrorDark = Color(0xFFF87171)
val MinimalOnErrorDark = Color(0xFF450A0A)
val MinimalErrorContainerDark = Color(0xFF7F1D1D)
val MinimalOnErrorContainerDark = Color(0xFFFEE2E2)

// ============================================================================
// Backward Compatibility Color Aliases
// Preserves seamless integration across existing screens, dialogs & charts.
// ============================================================================
val PrimaryBlue = BrandPrimaryLight
val PrimaryBlueDark = Color(0xFF1D4ED8)
val PrimaryBlueLight = BrandPrimaryDark
val PrimaryContainerLight = BrandPrimaryContainerLight
val PrimaryContainerDark = Color(0xFF1E293B)

val AccentTeal = BrandSecondaryLight
val AccentPurple = BrandTertiaryLight
val AccentPink = Color(0xFFEC4899)

val UrgentRed = Color(0xFFEF4444)
val HighOrange = Color(0xFFF97316)
val MediumAmber = Color(0xFFF59E0B)
val LowEmerald = Color(0xFF10B981)

val LightBackground = MinimalBackgroundLight
val LightSurface = MinimalSurfaceLight
val LightSurfaceVariant = MinimalSurfaceVariantLight
val LightOutline = MinimalOutlineVariantLight
val LightTextPrimary = MinimalOnSurfaceLight
val LightTextSecondary = MinimalOnSurfaceVariantLight

val DarkBackground = MinimalBackgroundDark
val DarkSurface = MinimalSurfaceDark
val DarkSurfaceVariant = MinimalSurfaceVariantDark
val DarkOutline = MinimalOutlineDark
val DarkTextPrimary = MinimalOnSurfaceDark
val DarkTextSecondary = MinimalOnSurfaceVariantDark

// Category Semantic Colors (Clean, high-legibility pastels & accents)
val CategoryWork = Color(0xFF3B82F6)
val CategoryPersonal = Color(0xFF8B5CF6)
val CategoryStudy = Color(0xFFF59E0B)
val CategoryShopping = Color(0xFFEC4899)
val CategoryHealth = Color(0xFF10B981)
val CategoryGeneral = Color(0xFF64748B)

// Priority Semantic Indicators (Clean minimal badges)
val PriorityUrgent = UrgentRed
val PriorityHigh = HighOrange
val PriorityMedium = MediumAmber
val PriorityLow = LowEmerald
val StatusDoneGreen = Color(0xFF10B981)
