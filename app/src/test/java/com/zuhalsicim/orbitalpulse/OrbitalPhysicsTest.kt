package com.zuhalsicim.orbitalpulse

import com.zuhalsicim.orbitalpulse.ai.FrontierMissionDirector
import com.zuhalsicim.orbitalpulse.physics.OrbitalPhysics
import com.zuhalsicim.orbitalpulse.physics.PropulsionMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OrbitalPhysicsTest {

    @Test
    fun earthToMarsHohmannTransferMatchesStandardAstrodynamics() {
        val sol = OrbitalPhysics.SOLAR_SYSTEM
        val earth = sol.planets.first { it.id == "earth" }
        val mars = sol.planets.first { it.id == "mars" }
        val plan = OrbitalPhysics.computeHohmannTransfer(sol, earth, mars, PropulsionMode.METHALOX)

        // Classic Earth -> Mars Hohmann transfer: ~5.59 km/s total delta-v, ~258.9 days
        assertEquals(5.59, plan.totalDeltaVKmS, 0.15)
        assertEquals(258.9, plan.transferDays, 2.5)
        assertTrue("Chemical propellant fraction should exceed 70%", plan.propellantMassFractionPct > 70.0)

        val ntpPlan = OrbitalPhysics.computeHohmannTransfer(sol, earth, mars, PropulsionMode.NUCLEAR_THERMAL)
        assertTrue("Nuclear thermal should dramatically cut propellant mass", ntpPlan.propellantMassFractionPct < 52.0)
    }

    @Test
    fun trappist1HabitableHopComputesValidCompactOrbitTransfer() {
        val t1 = OrbitalPhysics.TRAPPIST_1
        val d = t1.planets.first { it.id == "t1d" }
        val e = t1.planets.first { it.id == "t1e" }
        val plan = OrbitalPhysics.computeHohmannTransfer(t1, d, e, PropulsionMode.NUCLEAR_THERMAL)

        assertTrue("Transfer time should be under 3 Earth days in compact TRAPPIST-1", plan.transferDays in 1.5..3.5)
        assertTrue("Total delta-v should be positive", plan.totalDeltaVKmS > 2.0)
    }

    @Test
    fun frontierMissionDirectorParsesStructuredJsonDirective() {
        val json = """
            ```json
            {
              "systemId": "TRAPPIST_1",
              "originId": "t1d",
              "targetId": "t1e",
              "propulsion": "NUCLEAR_THERMAL",
              "timeWarp": 1.8,
              "headline": "TRAPPIST-1e Bio-Survey",
              "flightBrief": "Fast 2.5-day resonant transfer to habitable zone.",
              "riskAdvisory": "Monitor M8V UV flares."
            }
            ```
        """.trimIndent()

        val directive = FrontierMissionDirector.parseDirectiveJson(json, "Test Frontier LLM")
        assertEquals("TRAPPIST_1", directive.systemId)
        assertEquals("t1d", directive.originId)
        assertEquals("t1e", directive.targetId)
        assertEquals(PropulsionMode.NUCLEAR_THERMAL, directive.propulsion)
        assertEquals(1.8f, directive.timeWarp, 0.01f)
    }
}
