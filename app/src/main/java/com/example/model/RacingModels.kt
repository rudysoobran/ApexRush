package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R

enum class ControlMode(val label: String, val subtitle: String) {
    TOUCH_PADS("Touch Steer", "Thumb steering + Drift, Fire & Nitro pedals"),
    TILT_STEER("Tilt Steer", "Accelerometer steering + Right-thumb pedals"),
    GAMEPAD("Controller", "Bluetooth gamepad with custom button mapping")
}

enum class RaceDifficulty(
    val label: String,
    val aiSpeedFactor: Float,
    val rewardMultiplier: Float
) {
    ROOKIE("Rookie", 0.84f, 1.0f),
    PRO("Pro", 0.95f, 1.35f),
    APEX("Apex", 1.05f, 1.8f)
}

enum class UpgradePart(
    val title: String,
    val statLabel: String,
    val baseCost: Int,
    val maxLevel: Int = 5
) {
    TOP_SPEED("Twin-Scroll ECU", "Top Speed", 250, 5),
    ACCELERATION("Sequential Gearbox", "Acceleration", 240, 5),
    HANDLING("Carbon Aero & Slicks", "Handling", 220, 5),
    WEAPON("Mounted Weapon System", "Firepower", 280, 5);

    fun upgradeCost(currentLevel: Int): Int = baseCost * currentLevel
}

data class WeaponTierSpec(
    val level: Int,
    val name: String,
    val description: String,
    val damage: Int,
    val maxAmmo: Int,
    val fireCooldownSec: Float,
    val rechargeIntervalSec: Float,
    val projectilesPerShot: Int,
    val homingStrength: Float
)

data class LiveryPalette(
    val id: String,
    val name: String,
    val bodyColor: Color,
    val stripeColor: Color
)

data class CarSpec(
    val id: String,
    val name: String,
    val className: String,
    val tagline: String,
    val baseTopSpeedKmh: Int,
    val baseAcceleration: Float, // 0.6f..1.0f scale
    val baseHandling: Float,     // 0.6f..1.0f scale
    val baseNitroPower: Float,   // 0.6f..1.0f scale
    val unlockCost: Int,
    val defaultLiveryId: String
) {
    fun effectiveTopSpeedKmh(topSpeedLevel: Int): Int =
        baseTopSpeedKmh + (topSpeedLevel - 1) * 11

    fun effectiveAcceleration(accelLevel: Int): Float =
        (baseAcceleration + (accelLevel - 1) * 0.055f).coerceAtMost(1.15f)

    fun effectiveHandling(handlingLevel: Int): Float =
        (baseHandling + (handlingLevel - 1) * 0.05f).coerceAtMost(1.08f)

    fun effectiveNitro(weaponLevel: Int): Float =
        (baseNitroPower + (weaponLevel - 1) * 0.04f).coerceAtMost(1.05f)
}

data class TrackSegment(
    val curvature: Float,        // -1.2 (sharp left) to +1.2 (sharp right)
    val lengthMeters: Float,
    val slope: Float = 0f,
    val hasBoostPad: Boolean = false,
    val isTunnel: Boolean = false
)

data class TrackThemePalette(
    val skyTop: Color,
    val skyBottom: Color,
    val horizonGlow: Color,
    val groundOuter: Color,
    val groundStripe: Color,
    val roadAsphalt: Color,
    val roadStripe: Color,
    val curbPrimary: Color,
    val curbSecondary: Color,
    val laneMark: Color
)

data class TrackSpec(
    val id: String,
    val name: String,
    val location: String,
    val difficultyLabel: String,
    val laps: Int,
    val baseRewardCredits: Int,
    @DrawableRes val imageRes: Int,
    val palette: TrackThemePalette,
    val segments: List<TrackSegment>
) {
    val totalLapMeters: Float = segments.sumOf { it.lengthMeters.toDouble() }.toFloat()
    val lengthKm: Float = totalLapMeters / 1000f
}

object RacingCatalog {
    val weaponTiers: List<WeaponTierSpec> = listOf(
        WeaponTierSpec(
            level = 1,
            name = "Pulse Blaster Mk.I",
            description = "Single hood-mounted plasma repeater",
            damage = 38,
            maxAmmo = 12,
            fireCooldownSec = 0.28f,
            rechargeIntervalSec = 1.15f,
            projectilesPerShot = 1,
            homingStrength = 0f
        ),
        WeaponTierSpec(
            level = 2,
            name = "Twin Autocannon Mk.II",
            description = "Dual-barrel plasma bolts with wider spread",
            damage = 32,
            maxAmmo = 16,
            fireCooldownSec = 0.24f,
            rechargeIntervalSec = 1.00f,
            projectilesPerShot = 2,
            homingStrength = 0.4f
        ),
        WeaponTierSpec(
            level = 3,
            name = "Rail Repeater Mk.III",
            description = "High-energy twin bolts with target tracking",
            damage = 44,
            maxAmmo = 20,
            fireCooldownSec = 0.20f,
            rechargeIntervalSec = 0.85f,
            projectilesPerShot = 2,
            homingStrength = 1.2f
        ),
        WeaponTierSpec(
            level = 4,
            name = "Viper Seek-Pod Mk.IV",
            description = "Guided dual salvo + rapid recharge capacitors",
            damage = 55,
            maxAmmo = 24,
            fireCooldownSec = 0.17f,
            rechargeIntervalSec = 0.72f,
            projectilesPerShot = 2,
            homingStrength = 2.2f
        ),
        WeaponTierSpec(
            level = 5,
            name = "Apex Hyper-Array Mk.V",
            description = "Triple-stream homing plasma battery",
            damage = 48,
            maxAmmo = 30,
            fireCooldownSec = 0.14f,
            rechargeIntervalSec = 0.58f,
            projectilesPerShot = 3,
            homingStrength = 2.8f
        )
    )

    fun weaponForLevel(level: Int): WeaponTierSpec =
        weaponTiers.firstOrNull { it.level == level } ?: weaponTiers.first()

    val liveries: List<LiveryPalette> = listOf(
        LiveryPalette("crimson", "Apex Crimson", Color(0xFFFF2E4C), Color(0xFFFFFFFF)),
        LiveryPalette("cyan", "Nitro Cyan", Color(0xFF00E5FF), Color(0xFF0B0E14)),
        LiveryPalette("gold", "Solar Gold", Color(0xFFFFB800), Color(0xFF1A1F2B)),
        LiveryPalette("emerald", "Acid Emerald", Color(0xFF00E676), Color(0xFF0B0E14)),
        LiveryPalette("stealth", "Stealth Carbon", Color(0xFF2B3548), Color(0xFFFF2E4C)),
        LiveryPalette("pearl", "Titanium Pearl", Color(0xFFE6ECF7), Color(0xFF00E5FF))
    )

    fun liveryById(id: String): LiveryPalette =
        liveries.firstOrNull { it.id == id } ?: liveries.first()

    val cars: List<CarSpec> = listOf(
        CarSpec(
            id = "valkyrie_rs",
            name = "Valkyrie RS",
            className = "GT3 CLUBSPORT",
            tagline = "Razor-sharp front-engine chassis built for predictable late braking.",
            baseTopSpeedKmh = 278,
            baseAcceleration = 0.72f,
            baseHandling = 0.78f,
            baseNitroPower = 0.70f,
            unlockCost = 0,
            defaultLiveryId = "crimson"
        ),
        CarSpec(
            id = "kuro_gtr",
            name = "Kuro GT-R",
            className = "STREET TWIN-TURBO",
            tagline = "All-wheel-drive drift weapon with explosive corner-exit punch.",
            baseTopSpeedKmh = 294,
            baseAcceleration = 0.84f,
            baseHandling = 0.80f,
            baseNitroPower = 0.78f,
            unlockCost = 850,
            defaultLiveryId = "cyan"
        ),
        CarSpec(
            id = "solaris_v10",
            name = "Solaris V10",
            className = "SUPERCAR",
            tagline = "High-revving mid-engine screamer that dominates long straights.",
            baseTopSpeedKmh = 316,
            baseAcceleration = 0.88f,
            baseHandling = 0.82f,
            baseNitroPower = 0.85f,
            unlockCost = 1800,
            defaultLiveryId = "gold"
        ),
        CarSpec(
            id = "phantom_lmp",
            name = "Phantom LMP",
            className = "APEX PROTOTYPE",
            tagline = "Ground-effect carbon downforce prototype with dual cryo-boost.",
            baseTopSpeedKmh = 338,
            baseAcceleration = 0.94f,
            baseHandling = 0.92f,
            baseNitroPower = 0.92f,
            unlockCost = 3200,
            defaultLiveryId = "stealth"
        )
    )

    fun carById(id: String): CarSpec =
        cars.firstOrNull { it.id == id } ?: cars.first()

    val tracks: List<TrackSpec> = listOf(
        TrackSpec(
            id = "neon_tokyo",
            name = "Neo-Tokyo Expressway",
            location = "SHUTO BAY, JAPAN",
            difficultyLabel = "FAST SWEEPERS",
            laps = 3,
            baseRewardCredits = 450,
            imageRes = R.drawable.img_track_neon_tokyo,
            palette = TrackThemePalette(
                skyTop = Color(0xFF060913),
                skyBottom = Color(0xFF141B33),
                horizonGlow = Color(0xFF00E5FF),
                groundOuter = Color(0xFF0B101C),
                groundStripe = Color(0xFF11192B),
                roadAsphalt = Color(0xFF1F2533),
                roadStripe = Color(0xFF252D3D),
                curbPrimary = Color(0xFF00E5FF),
                curbSecondary = Color(0xFFFF2E4C),
                laneMark = Color(0xAA93A2BC)
            ),
            segments = listOf(
                TrackSegment(curvature = 0f, lengthMeters = 320f, hasBoostPad = true),
                TrackSegment(curvature = 0.45f, lengthMeters = 280f, slope = 0.1f),
                TrackSegment(curvature = 0f, lengthMeters = 220f, isTunnel = true),
                TrackSegment(curvature = -0.65f, lengthMeters = 300f, slope = -0.1f),
                TrackSegment(curvature = 0.30f, lengthMeters = 240f, hasBoostPad = true),
                TrackSegment(curvature = -0.40f, lengthMeters = 240f),
                TrackSegment(curvature = 0.75f, lengthMeters = 320f),
                TrackSegment(curvature = 0f, lengthMeters = 280f)
            )
        ),
        TrackSpec(
            id = "alpine_pass",
            name = "Stelvio Apex Pass",
            location = "DOLOMITES, ITALY",
            difficultyLabel = "TECHNICAL HAIRPINS",
            laps = 3,
            baseRewardCredits = 600,
            imageRes = R.drawable.img_track_alpine_pass,
            palette = TrackThemePalette(
                skyTop = Color(0xFF12182E),
                skyBottom = Color(0xFF3E3556),
                horizonGlow = Color(0xFFFF8A00),
                groundOuter = Color(0xFF13211E),
                groundStripe = Color(0xFF192B26),
                roadAsphalt = Color(0xFF262B35),
                roadStripe = Color(0xFF2E3440),
                curbPrimary = Color(0xFFFF2E4C),
                curbSecondary = Color(0xFFF4F7FC),
                laneMark = Color(0xCCFFFFFF)
            ),
            segments = listOf(
                TrackSegment(curvature = 0f, lengthMeters = 240f, slope = 0.25f),
                TrackSegment(curvature = -0.95f, lengthMeters = 280f, slope = 0.2f),
                TrackSegment(curvature = 0.90f, lengthMeters = 280f, slope = 0.1f),
                TrackSegment(curvature = -0.50f, lengthMeters = 200f, hasBoostPad = true),
                TrackSegment(curvature = 0.45f, lengthMeters = 210f, slope = -0.25f),
                TrackSegment(curvature = -0.85f, lengthMeters = 290f, slope = -0.2f),
                TrackSegment(curvature = 0.65f, lengthMeters = 240f),
                TrackSegment(curvature = 0f, lengthMeters = 260f, hasBoostPad = true)
            )
        ),
        TrackSpec(
            id = "desert_canyon",
            name = "Red Rock Canyon",
            location = "MOAB, UTAH",
            difficultyLabel = "HIGH-SPEED CHICANES",
            laps = 3,
            baseRewardCredits = 550,
            imageRes = R.drawable.img_track_desert_canyon,
            palette = TrackThemePalette(
                skyTop = Color(0xFF1F1224),
                skyBottom = Color(0xFF7A2D28),
                horizonGlow = Color(0xFFFFB800),
                groundOuter = Color(0xFF3A1D18),
                groundStripe = Color(0xFF47241D),
                roadAsphalt = Color(0xFF232127),
                roadStripe = Color(0xFF2B2830),
                curbPrimary = Color(0xFFFFB800),
                curbSecondary = Color(0xFFFF2E4C),
                laneMark = Color(0xCCFFB800)
            ),
            segments = listOf(
                TrackSegment(curvature = 0f, lengthMeters = 360f, hasBoostPad = true),
                TrackSegment(curvature = 0.60f, lengthMeters = 260f, slope = -0.15f),
                TrackSegment(curvature = -0.70f, lengthMeters = 240f),
                TrackSegment(curvature = 0.75f, lengthMeters = 240f, slope = 0.2f),
                TrackSegment(curvature = 0f, lengthMeters = 300f, hasBoostPad = true),
                TrackSegment(curvature = -0.80f, lengthMeters = 310f),
                TrackSegment(curvature = 0.40f, lengthMeters = 230f),
                TrackSegment(curvature = 0f, lengthMeters = 260f)
            )
        )
    )

    fun trackById(id: String): TrackSpec =
        tracks.firstOrNull { it.id == id } ?: tracks.first()
}
