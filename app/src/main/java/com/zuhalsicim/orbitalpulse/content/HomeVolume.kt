package com.zuhalsicim.orbitalpulse.content

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.core.ecs.AccessibilityComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.EulerAngles
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.PicoTheme
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.content.setAccessibilityActions
import com.zuhalsicim.orbitalpulse.ai.FrontierMissionDirector
import com.zuhalsicim.orbitalpulse.ai.MissionDirective
import com.zuhalsicim.orbitalpulse.physics.CelestialBody
import com.zuhalsicim.orbitalpulse.physics.OrbitalPhysics
import com.zuhalsicim.orbitalpulse.physics.PropulsionMode
import com.zuhalsicim.orbitalpulse.physics.StarSystem
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private class OrbitalSceneRig {
    val root = Entity()
    val starEntity = Entity()
    val planetEntities = mutableMapOf<String, Entity>()
    val orbitRingEntities = mutableListOf<Entity>()
    val saturnRingEntity = Entity()
    val probeEntity = Entity()
    var builtSystemId: String = ""
}

@Composable
fun HomeVolume() {
    val scope = rememberCoroutineScope()

    var activeSystem by remember { mutableStateOf(OrbitalPhysics.SOLAR_SYSTEM) }
    var originBody by remember { mutableStateOf(OrbitalPhysics.SOLAR_SYSTEM.planets[2]) } // Earth
    var targetBody by remember { mutableStateOf(OrbitalPhysics.SOLAR_SYSTEM.planets[3]) } // Mars
    var selectedBody by remember { mutableStateOf(OrbitalPhysics.SOLAR_SYSTEM.planets[3]) }
    var propulsion by remember { mutableStateOf(PropulsionMode.NUCLEAR_THERMAL) }

    var simDays by remember { mutableDoubleStateOf(0.0) }
    var timeWarp by remember { mutableFloatStateOf(1.5f) }
    var paused by remember { mutableStateOf(false) }
    var tiltDeg by remember { mutableFloatStateOf(22f) }
    var yawDeg by remember { mutableFloatStateOf(0f) }

    var transferActive by remember { mutableStateOf(true) }
    var transferProgress by remember { mutableFloatStateOf(0.15f) }

    var aiDirective by remember {
        mutableStateOf<MissionDirective>(
            FrontierMissionDirector.deterministicPlan(
                "mars",
                "Local Astrodynamics Director (PICO OS 6 Spatial SDK 6.3.4)",
            )
        )
    }
    var aiBusy by remember { mutableStateOf(false) }

    val transferPlan = remember(activeSystem, originBody, targetBody, propulsion) {
        OrbitalPhysics.computeHohmannTransfer(activeSystem, originBody, targetBody, propulsion)
    }

    val sceneRig = remember { OrbitalSceneRig() }

    // 30 Hz orbital mechanics & transfer probe clock
    LaunchedEffect(paused, timeWarp, transferActive) {
        while (true) {
            delay(33L)
            if (!paused) {
                simDays += 0.45 * timeWarp
                yawDeg = (yawDeg + 0.14f * timeWarp) % 360f
                if (transferActive) {
                    transferProgress += 0.0045f * timeWarp
                    if (transferProgress > 1.0f) transferProgress = 0.0f
                }
            }
        }
    }

    fun switchSystem(next: StarSystem) {
        activeSystem = next
        originBody = next.planets[2]
        targetBody = next.planets[3]
        selectedBody = next.planets[3]
        transferProgress = 0.0f
        transferActive = true
    }

    fun applyDirective(d: MissionDirective) {
        val sys = OrbitalPhysics.ALL_SYSTEMS.firstOrNull { it.id == d.systemId } ?: OrbitalPhysics.SOLAR_SYSTEM
        activeSystem = sys
        originBody = sys.planets.firstOrNull { it.id == d.originId } ?: sys.planets[2]
        targetBody = sys.planets.firstOrNull { it.id == d.targetId && it.id != originBody.id } ?: sys.planets[3]
        selectedBody = targetBody
        propulsion = d.propulsion
        timeWarp = d.timeWarp
        transferProgress = 0.0f
        transferActive = true
        aiDirective = d
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Real 3D Volumetric PICO Spatial ECS Hologram
        SpatialView(
            modifier = Modifier.fillMaxSize(),
            initial = { content, _ ->
                content.addEntity(sceneRig.root)
                rebuildStarSystemEntities(sceneRig, activeSystem)
            },
            update = { content, _ ->
                if (sceneRig.builtSystemId != activeSystem.id) {
                    rebuildStarSystemEntities(sceneRig, activeSystem)
                }

                // Tilt & gently rotate the entire 3D orbital tabletop in the volume
                sceneRig.root.components.set(
                    TransformComponent(
                        position = Vector3(0.0f, 0.08f, 0.0f),
                        rotation = EulerAngles(tiltDeg, yawDeg, 0f).toQuat(),
                        scale = Vector3(1f, 1f, 1f),
                    )
                )

                // Update every planet along its Keplerian orbit + semantic accessibility contract
                activeSystem.planets.forEachIndexed { idx, planet ->
                    val entity = sceneRig.planetEntities[planet.id] ?: return@forEachIndexed
                    val pos = OrbitalPhysics.planetPosition3D(planet, simDays, phaseOffsetRad = idx * 1.15)
                    val isSelected = planet.id == selectedBody.id || planet.id == targetBody.id
                    val s = if (isSelected) 1.32f else 1.0f
                    entity.components.set(
                        TransformComponent(
                            position = Vector3(pos.x, pos.y, pos.z),
                            rotation = EulerAngles(0f, (simDays.toFloat() * 4f) % 360f, 0f).toQuat(),
                            scale = Vector3(s, s, s),
                        )
                    )
                    entity.components.set(
                        AccessibilityComponent(
                            label = "${planet.name} (${activeSystem.name})",
                            value = "%.2f AU, %.2fg, %dK".format(
                                planet.semiMajorAxisAu,
                                planet.surfaceGravityG,
                                planet.meanTempK,
                            ),
                        )
                    )
                    content.setAccessibilityActions(entity, semanticId = "planet_${planet.id}") {
                        onClick(label = "Select ${planet.name} as mission target") {
                            selectedBody = planet
                            if (planet.id != originBody.id) {
                                targetBody = planet
                                transferProgress = 0.0f
                                transferActive = true
                            }
                            true
                        }
                    }
                    if (planet.hasRing) {
                        sceneRig.saturnRingEntity.components.set(
                            TransformComponent(
                                position = Vector3(pos.x, pos.y, pos.z),
                                rotation = EulerAngles(26.7f, 0f, 0f).toQuat(),
                                scale = Vector3(s, s, s),
                            )
                        )
                    }
                }

                // Update live 3D Hohmann Transfer Spacecraft Probe
                val probePos = OrbitalPhysics.transferProbePosition3D(
                    origin = originBody,
                    target = targetBody,
                    progress = transferProgress,
                )
                sceneRig.probeEntity.enabled = transferActive
                sceneRig.probeEntity.components.set(
                    TransformComponent(
                        position = Vector3(probePos.x, probePos.y, probePos.z),
                        rotation = EulerAngles(0f, transferProgress * 180f, 90f).toQuat(),
                        scale = Vector3(1f, 1f, 1f),
                    )
                )
                sceneRig.probeEntity.components.set(
                    AccessibilityComponent(
                        label = "OrbitalPulse Transfer Probe",
                        value = "${originBody.name} to ${targetBody.name}, ${(transferProgress * 100).toInt()}% complete",
                    )
                )
            },
        )

        // 2. Floating Native PICO Spatial Glass Mission Control Deck (bottom of volume)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xE009101E))
                .border(1.dp, Color(0x6638BDF8), RoundedCornerShape(24.dp))
                .padding(18.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Header + Star System Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "ORBITAL PULSE · PICO SPATIAL MISSION LAB",
                        color = Color(0xFF38BDF8),
                        fontSize = 13.sp,
                    )
                    Text(
                        text = "${activeSystem.name} — ${activeSystem.starName}",
                        style = PicoTheme.typography.titleLarge,
                        color = Color.White,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { switchSystem(OrbitalPhysics.SOLAR_SYSTEM) }) {
                        Text(if (activeSystem.id == "SOL") "● Solar System" else "Solar System")
                    }
                    Button(onClick = { switchSystem(OrbitalPhysics.TRAPPIST_1) }) {
                        Text(if (activeSystem.id == "TRAPPIST_1") "● TRAPPIST-1 (7 Exo)" else "TRAPPIST-1")
                    }
                }
            }

            // Live Hohmann Astrodynamics Telemetry Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xAA0F1C33), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0x4410B981), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MetricCol("TRAJECTORY", "${originBody.name} → ${targetBody.name}", Color(0xFF6EE7B7))
                MetricCol("TOTAL Δv", "%.2f km/s".format(transferPlan.totalDeltaVKmS), Color(0xFF38BDF8))
                MetricCol("FLIGHT TIME", "%.1f days".format(transferPlan.transferDays), Color.White)
                MetricCol("PROPELLANT", "%.1f%% mass".format(transferPlan.propellantMassFractionPct), Color(0xFFFCD34D))
                MetricCol("PROBE", "${(transferProgress * 100).toInt()}%", Color(0xFF34D399))
            }

            // Planet Target Selector Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                activeSystem.planets.forEach { planet ->
                    val marker = when (planet.id) {
                        originBody.id -> "OUT: "
                        targetBody.id -> "TGT: "
                        else -> ""
                    }
                    Button(
                        onClick = {
                            selectedBody = planet
                            if (planet.id != originBody.id) {
                                targetBody = planet
                                transferProgress = 0.0f
                                transferActive = true
                            }
                        },
                    ) {
                        Text("$marker${planet.name}", fontSize = 12.sp)
                    }
                }
            }

            // AI Mission Director Brief + One-Tap Frontier Presets
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xAA111A2E), RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0x44A855F7), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "AI FLIGHT DIRECTOR · ${aiDirective.headline}  [${aiDirective.source}]",
                    color = Color(0xFFC084FC),
                    fontSize = 13.sp,
                )
                Text(text = aiDirective.flightBrief, color = Color(0xFFE2E8F0), fontSize = 13.sp)
                Text(text = "Advisory: ${aiDirective.riskAdvisory}", color = Color(0xFFFDE68A), fontSize = 12.sp)
                Spacer(modifier = Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FrontierMissionDirector.PRESETS.forEach { preset ->
                        Button(
                            enabled = !aiBusy,
                            onClick = {
                                scope.launch {
                                    aiBusy = true
                                    val directive = FrontierMissionDirector.planMission(preset.prompt)
                                    applyDirective(directive)
                                    aiBusy = false
                                }
                            },
                        ) {
                            Text(preset.buttonLabel, fontSize = 12.sp)
                        }
                    }
                }
            }

            // Propulsion, Time Warp & Volume Tilt Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PropulsionMode.entries.forEach { mode ->
                        Button(onClick = { propulsion = mode }) {
                            val prefix = if (propulsion == mode) "● " else ""
                            Text("$prefix${mode.name.replace('_', ' ')}", fontSize = 11.sp)
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { paused = !paused }) {
                        Text(if (paused) "▶ Play" else "❚❚ Pause", fontSize = 12.sp)
                    }
                    Button(onClick = { timeWarp = if (timeWarp >= 3.0f) 0.5f else timeWarp + 0.75f }) {
                        Text("Warp %.1fx".format(timeWarp), fontSize = 12.sp)
                    }
                    Button(onClick = { tiltDeg = if (tiltDeg > 40f) 10f else tiltDeg + 15f }) {
                        Text("Tilt ${tiltDeg.toInt()}°", fontSize = 12.sp)
                    }
                    Button(onClick = {
                        transferProgress = 0.0f
                        transferActive = true
                    }) {
                        Text("🚀 Relaunch", fontSize = 12.sp)
                    }
                }
            }

            // Selected Planet Quick Science Fact Line
            Text(
                text = "Selected: ${selectedBody.name} · %.3f AU · Period %.1f d · Gravity %.2fg · Temp %dK — %s"
                    .format(
                        selectedBody.semiMajorAxisAu,
                        selectedBody.orbitalPeriodDays,
                        selectedBody.surfaceGravityG,
                        selectedBody.meanTempK,
                        selectedBody.summary,
                    ),
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun MetricCol(label: String, value: String, color: Color) {
    Column {
        Text(text = label, color = Color(0xFF94A3B8), fontSize = 10.sp)
        Spacer(modifier = Modifier.height(2.dp))
        Text(text = value, color = color, fontSize = 14.sp)
    }
}

private fun rebuildStarSystemEntities(rig: OrbitalSceneRig, system: StarSystem) {
    // Detach previous children cleanly
    rig.planetEntities.values.forEach { rig.root.removeChild(it) }
    rig.planetEntities.clear()
    rig.orbitRingEntities.forEach { rig.root.removeChild(it) }
    rig.orbitRingEntities.clear()
    rig.root.removeChild(rig.starEntity)
    rig.root.removeChild(rig.saturnRingEntity)
    rig.root.removeChild(rig.probeEntity)

    // 1. Glowing Star Sphere
    val starMat = UnlitMaterial.create().apply {
        setBaseColor(Color4(system.starColorRgb.first, system.starColorRgb.second, system.starColorRgb.third, 1.0f))
    }
    rig.starEntity.components.set(ModelComponent(MeshResource.createSphere(system.starRadiusMeters), starMat))
    rig.starEntity.components.set(TransformComponent(Vector3(0f, 0f, 0f), EulerAngles(0f, 0f, 0f), Vector3(1f, 1f, 1f)))
    rig.root.addChild(rig.starEntity)

    // 2. Orbit Rings + PBR Planets
    system.planets.forEach { planet ->
        val ringColor = if (planet.habitableZone) Color4(0.08f, 0.78f, 0.56f, 0.85f) else Color4(0.32f, 0.45f, 0.68f, 0.65f)
        val ringMat = UnlitMaterial.create().apply { setBaseColor(ringColor) }
        val ringEntity = Entity().apply {
            components.set(ModelComponent(MeshResource.createTorus(planet.visualOrbitMeters, 0.0014f), ringMat))
            components.set(TransformComponent(Vector3(0f, 0f, 0f), EulerAngles(90f, 0f, 0f), Vector3(1f, 1f, 1f)))
        }
        rig.orbitRingEntities.add(ringEntity)
        rig.root.addChild(ringEntity)

        val pMat = PhysicallyBasedMaterial.create().apply {
            setBaseColor(Color4(planet.colorRgb.first, planet.colorRgb.second, planet.colorRgb.third, 1.0f))
            setEmissiveColor(Color4(planet.colorRgb.first * 0.25f, planet.colorRgb.second * 0.25f, planet.colorRgb.third * 0.25f, 1.0f))
            setRoughness(0.55f)
            setMetallic(0.15f)
        }
        val pEntity = Entity().apply {
            components.set(ModelComponent(MeshResource.createSphere(planet.visualRadiusMeters), pMat))
        }
        rig.planetEntities[planet.id] = pEntity
        rig.root.addChild(pEntity)

        if (planet.hasRing) {
            val sRingMat = UnlitMaterial.create().apply { setBaseColor(Color4(0.92f, 0.84f, 0.62f, 0.85f)) }
            rig.saturnRingEntity.components.set(
                ModelComponent(MeshResource.createTorus(planet.visualRadiusMeters * 1.75f, 0.0045f), sRingMat)
            )
            rig.root.addChild(rig.saturnRingEntity)
        }
    }

    // 3. Glowing Cyan Spacecraft Transfer Probe
    val probeMat = UnlitMaterial.create().apply { setBaseColor(Color4(0.15f, 0.96f, 0.88f, 1.0f)) }
    rig.probeEntity.components.set(ModelComponent(MeshResource.createCone(0.026f, 0.010f), probeMat))
    rig.root.addChild(rig.probeEntity)

    rig.builtSystemId = system.id
}
