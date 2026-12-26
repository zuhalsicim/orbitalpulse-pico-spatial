package com.zuhalsicim.orbitalpulse.physics

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class StarSystem(
    val id: String,
    val name: String,
    val starName: String,
    val starMassSolar: Double, // in solar masses
    val starColorRgb: Triple<Float, Float, Float>,
    val starRadiusMeters: Float,
    val planets: List<CelestialBody>,
)

data class CelestialBody(
    val id: String,
    val name: String,
    val semiMajorAxisAu: Double,
    val orbitalPeriodDays: Double,
    val surfaceGravityG: Double,
    val meanTempK: Int,
    val visualOrbitMeters: Float,
    val visualRadiusMeters: Float,
    val colorRgb: Triple<Float, Float, Float>,
    val hasRing: Boolean = false,
    val habitableZone: Boolean = false,
    val summary: String,
)

enum class PropulsionMode(val label: String, val ispSeconds: Double) {
    METHALOX("Methalox Chemical (380s Isp)", 380.0),
    NUCLEAR_THERMAL("Nuclear Thermal (900s Isp)", 900.0),
    ION_HALL("Hall-Effect Electric (2400s Isp)", 2400.0),
}

data class HohmannTransferPlan(
    val systemId: String,
    val origin: CelestialBody,
    val target: CelestialBody,
    val departureDeltaVKmS: Double,
    val arrivalDeltaVKmS: Double,
    val totalDeltaVKmS: Double,
    val transferDays: Double,
    val launchPhaseAngleDeg: Double,
    val propellantMassFractionPct: Double,
    val propulsion: PropulsionMode,
)

data class Vec3f(val x: Float, val y: Float, val z: Float)

object OrbitalPhysics {
    // Standard gravitational parameter of the Sun in km^3 / s^2
    private const val MU_SUN_KM3_S2 = 1.3271244e11
    private const val AU_IN_KM = 149_597_870.7
    private const val G0_KM_S2 = 0.00980665

    val SOLAR_SYSTEM = StarSystem(
        id = "SOL",
        name = "Solar System",
        starName = "Sol (G2V Yellow Dwarf)",
        starMassSolar = 1.0,
        starColorRgb = Triple(1.0f, 0.82f, 0.25f),
        starRadiusMeters = 0.048f,
        planets = listOf(
            CelestialBody("mercury", "Mercury", 0.387, 87.97, 0.38, 440, 0.095f, 0.011f, Triple(0.68f, 0.65f, 0.62f), summary = "Innermost rocky world; extreme 600K day/night swing."),
            CelestialBody("venus", "Venus", 0.723, 224.70, 0.90, 737, 0.135f, 0.016f, Triple(0.92f, 0.76f, 0.48f), summary = "Super-greenhouse CO2 atmosphere; 92 bar surface pressure."),
            CelestialBody("earth", "Earth", 1.000, 365.25, 1.00, 288, 0.180f, 0.018f, Triple(0.18f, 0.58f, 0.96f), habitableZone = true, summary = "Reference biosphere; 1.00 AU baseline for Hohmann launches."),
            CelestialBody("mars", "Mars", 1.524, 686.98, 0.38, 210, 0.230f, 0.014f, Triple(0.86f, 0.34f, 0.20f), habitableZone = true, summary = "Primary human transfer target; 259-day Hohmann window."),
            CelestialBody("jupiter", "Jupiter", 5.204, 4332.59, 2.53, 165, 0.295f, 0.032f, Triple(0.84f, 0.67f, 0.49f), summary = "Gas giant gravity-assist hub; Europa/Ganymede subsurface oceans."),
            CelestialBody("saturn", "Saturn", 9.582, 10759.22, 1.07, 134, 0.365f, 0.026f, Triple(0.91f, 0.82f, 0.56f), hasRing = true, summary = "Ringed giant; Enceladus cryovolcanic plumes & Titan methane seas."),
        ),
    )

    val TRAPPIST_1 = StarSystem(
        id = "TRAPPIST_1",
        name = "TRAPPIST-1 Exoplanets",
        starName = "TRAPPIST-1 (M8V Red Dwarf)",
        starMassSolar = 0.0898,
        starColorRgb = Triple(0.98f, 0.32f, 0.16f),
        starRadiusMeters = 0.044f,
        planets = listOf(
            CelestialBody("t1b", "TRAPPIST-1b", 0.01154, 1.51, 1.10, 400, 0.095f, 0.014f, Triple(0.75f, 0.42f, 0.30f), summary = "Tidally locked inner world; intense stellar irradiance."),
            CelestialBody("t1c", "TRAPPIST-1c", 0.01580, 2.42, 1.09, 342, 0.140f, 0.015f, Triple(0.84f, 0.64f, 0.42f), summary = "Rocky super-Venus candidate observed by JWST."),
            CelestialBody("t1d", "TRAPPIST-1d", 0.02227, 4.05, 0.62, 288, 0.185f, 0.013f, Triple(0.55f, 0.78f, 0.74f), habitableZone = true, summary = "Inner edge of habitable zone; low 0.62g escape barrier."),
            CelestialBody("t1e", "TRAPPIST-1e", 0.02925, 6.10, 0.82, 251, 0.235f, 0.017f, Triple(0.16f, 0.74f, 0.88f), habitableZone = true, summary = "Prime Earth-like rocky exoplanet inside temperate zone."),
            CelestialBody("t1f", "TRAPPIST-1f", 0.03849, 9.21, 0.95, 219, 0.290f, 0.017f, Triple(0.45f, 0.68f, 0.92f), habitableZone = true, summary = "Water-rich temperate world; 9.2-day year."),
            CelestialBody("t1g", "TRAPPIST-1g", 0.04683, 12.35, 1.03, 199, 0.345f, 0.019f, Triple(0.62f, 0.56f, 0.86f), habitableZone = true, summary = "Largest planet in TRAPPIST-1 system; dense volatile envelope."),
        ),
    )

    val ALL_SYSTEMS = listOf(SOLAR_SYSTEM, TRAPPIST_1)

    /**
     * Computes exact analytical Hohmann elliptical transfer parameters using the Vis-Viva
     * and Tsiolkovsky rocket equations.
     */
    fun computeHohmannTransfer(
        system: StarSystem,
        origin: CelestialBody,
        target: CelestialBody,
        propulsion: PropulsionMode = PropulsionMode.METHALOX,
    ): HohmannTransferPlan {
        val mu = MU_SUN_KM3_S2 * system.starMassSolar
        val r1 = origin.semiMajorAxisAu * AU_IN_KM
        val r2 = target.semiMajorAxisAu * AU_IN_KM
        val aTransfer = 0.5 * (r1 + r2)

        val vCirc1 = sqrt(mu / r1)
        val vCirc2 = sqrt(mu / r2)
        val vTrans1 = sqrt(mu * (2.0 / r1 - 1.0 / aTransfer))
        val vTrans2 = sqrt(mu * (2.0 / r2 - 1.0 / aTransfer))

        val dv1 = abs(vTrans1 - vCirc1)
        val dv2 = abs(vCirc2 - vTrans2)
        val totalDv = dv1 + dv2

        val transferSec = PI * sqrt(aTransfer.pow(3.0) / mu)
        val transferDays = transferSec / 86_400.0

        val targetMeanMotionDegPerDay = 360.0 / target.orbitalPeriodDays
        val phaseAngleDeg = 180.0 - (targetMeanMotionDegPerDay * transferDays) % 360.0

        // Tsiolkovsky rocket equation: m_prop / m_0 = 1 - exp(-dv / (Isp * g0))
        val ve = propulsion.ispSeconds * G0_KM_S2
        val propFracPct = (1.0 - exp(-totalDv / ve)) * 100.0

        return HohmannTransferPlan(
            systemId = system.id,
            origin = origin,
            target = target,
            departureDeltaVKmS = dv1,
            arrivalDeltaVKmS = dv2,
            totalDeltaVKmS = totalDv,
            transferDays = transferDays,
            launchPhaseAngleDeg = phaseAngleDeg,
            propellantMassFractionPct = propFracPct.coerceIn(0.0, 99.9),
            propulsion = propulsion,
        )
    }

    /**
     * Visual 3D orbital coordinates in meters inside the 960dp Spatial Volume.
     */
    fun planetPosition3D(body: CelestialBody, simDays: Double, phaseOffsetRad: Double = 0.0): Vec3f {
        // Compress outer-planet visual angular rate gently while preserving Kepler ordering
        val compressedPeriod = sqrt(body.orbitalPeriodDays).coerceAtLeast(1.2) * 8.0
        val angle = (2.0 * PI * (simDays / compressedPeriod)) + phaseOffsetRad
        val x = (body.visualOrbitMeters * cos(angle)).toFloat()
        val z = (body.visualOrbitMeters * sin(angle)).toFloat()
        return Vec3f(x, 0f, z)
    }

    /**
     * Smooth 3D elliptical Hohmann transfer probe position for progress t in [0, 1].
     */
    fun transferProbePosition3D(
        origin: CelestialBody,
        target: CelestialBody,
        progress: Float,
        launchAngleRad: Double = 0.0,
    ): Vec3f {
        val t = progress.coerceIn(0f, 1f).toDouble()
        val r1 = origin.visualOrbitMeters.toDouble()
        val r2 = target.visualOrbitMeters.toDouble()
        val a = 0.5 * (r1 + r2)
        val e = abs(r2 - r1) / (r1 + r2)
        // True anomaly sweeps 0 -> PI along the Hohmann half-ellipse
        val theta = PI * t
        val r = if (r2 >= r1) {
            (a * (1.0 - e * e)) / (1.0 + e * cos(theta))
        } else {
            (a * (1.0 - e * e)) / (1.0 - e * cos(theta))
        }
        val worldAngle = launchAngleRad + theta
        val yArc = (sin(PI * t) * 0.025).toFloat() // subtle 3D elevation ribbon for clarity in XR
        return Vec3f(
            x = (r * cos(worldAngle)).toFloat(),
            y = yArc,
            z = (r * sin(worldAngle)).toFloat(),
        )
    }
}
