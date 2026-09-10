// Exact evaluated Gift WGSL; see NOTICE.
globalThis.GIFT_DREAM_SHADER = "\n  struct DreamUniforms {\n    resolution: vec2f,\n    time: f32,\n    moonTime: f32,\n    pointer: vec4f,\n    touch: vec4f,\n    audio: vec4f,\n    fluidSurfacePulse: vec4f,\n    morphs: vec4f,\n    playback: vec4f,\n    composition: vec4f,\n    calendarGeometry: vec4f,\n  };\n\n  struct CoreConstants {\n    w0: f32,\n    dec: vec4f,\n  };\n\n  struct CoreInput {\n    uv: vec2f,\n    layerShift: f32,\n  };\n\n  struct SphereGeometry {\n    screenUv: vec2f,\n    spherePoint: vec2f,\n    sphereDistance: f32,\n    sphereZ: f32,\n    sphereRadius: f32,\n    sphereMask: f32,\n    sceneTime: f32,\n    uv: vec2f,\n    morph: f32,\n  };\n\n  @group(0) @binding(0) var<uniform> dream: DreamUniforms;\n\n  const NUM_LAYERS: f32 = 16.0;\n  const ITER: i32 = 23;\n  const PI: f32 = 3.14159265359;\n  override EXPERIMENT_VARIANT: u32 = 0u;\n\n  @vertex\n  fn vertexMain(@builtin(vertex_index) vertexIndex: u32) -> @builtin(position) vec4f {\n    var positions = array<vec2f, 3>(\n      vec2f(-1.0, -1.0),\n      vec2f(3.0, -1.0),\n      vec2f(-1.0, 3.0),\n    );\n    return vec4f(positions[vertexIndex], 0.0, 1.0);\n  }\n\n  fn makeCoreConstants(sceneTime: f32) -> CoreConstants {\n    let shiftedTime = sceneTime + 78.0;\n    let w0 = 3.0 * sin(shiftedTime * 0.1);\n    let dec = vec4f(1.0, 0.9, 0.1, 0.15)\n      + vec4f(0.06 * cos(shiftedTime * 0.1), 0.0, 0.0, 0.14 * cos(shiftedTime * 0.23))\n      + vec4f(\n        dream.audio.y * 0.012,\n        dream.audio.z * 0.008,\n        dream.audio.w * 0.006,\n        dream.audio.x * 0.01,\n      );\n    return CoreConstants(w0, dec);\n  }\n\n  fn resolveIterationLimit() -> i32 {\n    return min(ITER, max(1, i32(dream.playback.z)));\n  }\n\n  fn texBaseline(point: vec3f, sceneTime: f32) -> vec4f {\n    let shiftedTime = sceneTime + 78.0;\n    var value = vec4f(point, 3.0 * sin(shiftedTime * 0.1));\n    let dec = vec4f(1.0, 0.9, 0.1, 0.15)\n      + vec4f(0.06 * cos(shiftedTime * 0.1), 0.0, 0.0, 0.14 * cos(shiftedTime * 0.23))\n      + vec4f(\n        dream.audio.y * 0.012,\n        dream.audio.z * 0.008,\n        dream.audio.w * 0.006,\n        dream.audio.x * 0.01,\n      );\n    for (var iteration: i32 = 1; iteration <= ITER; iteration += 1) {\n      if (iteration > resolveIterationLimit()) { break; }\n      let next = abs(value / dot(value, value) - dec);\n      value = vec4f(next.x, next.z, next.y, next.w);\n    }\n    return value;\n  }\n\n  fn texPrecomputed(point: vec3f, constants: CoreConstants) -> vec4f {\n    var value = vec4f(point, constants.w0);\n    for (var iteration: i32 = 1; iteration <= ITER; iteration += 1) {\n      if (iteration > resolveIterationLimit()) { break; }\n      let next = abs(value / dot(value, value) - constants.dec);\n      value = vec4f(next.x, next.z, next.y, next.w);\n    }\n    return value;\n  }\n\n  fn texFinalXyz(point: vec3f, sceneTime: f32) -> vec3f {\n    let shiftedTime = sceneTime + 78.0;\n    var value = vec4f(point, 3.0 * sin(shiftedTime * 0.1));\n    let dec = vec4f(1.0, 0.9, 0.1, 0.15)\n      + vec4f(0.06 * cos(shiftedTime * 0.1), 0.0, 0.0, 0.14 * cos(shiftedTime * 0.23))\n      + vec4f(\n        dream.audio.y * 0.012,\n        dream.audio.z * 0.008,\n        dream.audio.w * 0.006,\n        dream.audio.x * 0.01,\n      );\n    for (var iteration: i32 = 1; iteration < ITER; iteration += 1) {\n      if (iteration >= resolveIterationLimit()) { break; }\n      let next = abs(value / dot(value, value) - dec);\n      value = vec4f(next.x, next.z, next.y, next.w);\n    }\n    let finalNext = abs(value.xyz / dot(value, value) - dec.xyz);\n    return vec3f(finalNext.x, finalNext.z, finalNext.y);\n  }\n\n  fn texPrecomputedFinalXyz(point: vec3f, constants: CoreConstants) -> vec3f {\n    var value = vec4f(point, constants.w0);\n    for (var iteration: i32 = 1; iteration < ITER; iteration += 1) {\n      if (iteration >= resolveIterationLimit()) { break; }\n      let next = abs(value / dot(value, value) - constants.dec);\n      value = vec4f(next.x, next.z, next.y, next.w);\n    }\n    let finalNext = abs(value.xyz / dot(value, value) - constants.dec.xyz);\n    return vec3f(finalNext.x, finalNext.z, finalNext.y);\n  }\n\n  fn descendingSmoothstep(edge0: f32, edge1: f32, value: f32) -> f32 {\n    let interval = clamp((value - edge0) / (edge1 - edge0), 0.0, 1.0);\n    return interval * interval * (3.0 - 2.0 * interval);\n  }\n\n  fn layerSample(\n    warpedUv: vec2f,\n    layerShift: f32,\n    sceneTime: f32,\n    layer: i32,\n  ) -> vec4f {\n    let layerIndex = f32(layer) / NUM_LAYERS;\n    let depth = fract(layerIndex + sceneTime * 0.3);\n    let scale = mix(5.0, 0.5, depth);\n    let fade = depth * descendingSmoothstep(1.0, 0.9, depth);\n    return vec4f(warpedUv * scale, layerIndex * 4.0 + layerShift, fade);\n  }\n\n  fn accumulateBaseline(warpedUv: vec2f, layerShift: f32, sceneTime: f32) -> vec3f {\n    var color = vec3f(0.0);\n    for (var layer: i32 = 0; layer <= 16; layer += 1) {\n      let sample = layerSample(warpedUv, layerShift, sceneTime, layer);\n      color += texBaseline(sample.xyz, sceneTime).xyz * sample.w;\n    }\n    return color;\n  }\n\n  fn accumulatePrecomputed(warpedUv: vec2f, layerShift: f32, sceneTime: f32) -> vec3f {\n    let constants = makeCoreConstants(sceneTime);\n    var color = vec3f(0.0);\n    for (var layer: i32 = 0; layer <= 16; layer += 1) {\n      let sample = layerSample(warpedUv, layerShift, sceneTime, layer);\n      color += texPrecomputed(sample.xyz, constants).xyz * sample.w;\n    }\n    return color;\n  }\n\n  fn accumulateFinalXyz(warpedUv: vec2f, layerShift: f32, sceneTime: f32) -> vec3f {\n    var color = vec3f(0.0);\n    for (var layer: i32 = 0; layer <= 16; layer += 1) {\n      let sample = layerSample(warpedUv, layerShift, sceneTime, layer);\n      color += texFinalXyz(sample.xyz, sceneTime) * sample.w;\n    }\n    return color;\n  }\n\n  fn accumulatePrecomputedFinalXyz(\n    warpedUv: vec2f,\n    layerShift: f32,\n    sceneTime: f32,\n  ) -> vec3f {\n    let constants = makeCoreConstants(sceneTime);\n    var color = vec3f(0.0);\n    for (var layer: i32 = 0; layer <= 16; layer += 1) {\n      let sample = layerSample(warpedUv, layerShift, sceneTime, layer);\n      color += texPrecomputedFinalXyz(sample.xyz, constants) * sample.w;\n    }\n    return color;\n  }\n\n  fn accumulateCore(warpedUv: vec2f, layerShift: f32, sceneTime: f32) -> vec3f {\n    if (EXPERIMENT_VARIANT == 1u) {\n      return accumulatePrecomputed(warpedUv, layerShift, sceneTime);\n    }\n    if (EXPERIMENT_VARIANT == 2u) {\n      return accumulateFinalXyz(warpedUv, layerShift, sceneTime);\n    }\n    if (EXPERIMENT_VARIANT == 6u) {\n      return accumulatePrecomputedFinalXyz(warpedUv, layerShift, sceneTime);\n    }\n    return accumulateBaseline(warpedUv, layerShift, sceneTime);\n  }\n\n  fn resolveDynamicCoreInput(uv: vec2f, screenUv: vec2f, sceneTime: f32) -> CoreInput {\n    let audioDrift = vec2f(sin(sceneTime * 0.11), cos(sceneTime * 0.09))\n      * dream.audio.z * 0.006;\n    let audioUv = uv * (1.0 - dream.audio.y * 0.028) + audioDrift;\n    let pointerDelta = screenUv - dream.pointer.xy;\n    let multiTouch = smoothstep(1.05, 2.0, dream.touch.z);\n    let influenceRadius = 0.035 + dream.touch.x * 0.52 + multiTouch * 0.035;\n    let influence = dream.pointer.w\n      * exp(-dot(pointerDelta, pointerDelta) / max(0.018, influenceRadius));\n    let pull = influence * (0.045 + dream.touch.y * 0.075 + dream.touch.x * 0.055);\n    let swirl = influence\n      * (0.007 + dream.pointer.z * 0.024 + multiTouch * (0.012 + dream.touch.x * 0.018));\n    let tangent = vec2f(-pointerDelta.y, pointerDelta.x);\n    let calendarCharge = dream.composition.y\n      * exp(-dot(pointerDelta, pointerDelta) / 0.12);\n    var warpedUv = audioUv - pointerDelta * pull + tangent\n      * (swirl + calendarCharge * 0.022);\n    warpedUv *= 1.0 - multiTouch * dream.pointer.w * (0.025 + dream.touch.x * 0.08);\n    let layerShift = influence\n      * (0.045 + dream.pointer.z * 0.07 + dream.touch.y * 0.08 + dream.touch.x * 0.16)\n      + dream.audio.z * 0.16 + dream.audio.w * 0.055\n      + calendarCharge * 0.11;\n    return CoreInput(warpedUv, layerShift);\n  }\n\n  fn finishDynamicColor(accumulated: vec3f) -> vec3f {\n    var color = accumulated;\n    color /= NUM_LAYERS;\n    color *= vec3f(2.0, 1.0, 2.0);\n    color = pow(color, vec3f(0.5));\n    color *= (1.0 + dream.audio.x * 0.13 + dream.audio.y * 0.08)\n      * vec3f(\n        1.0 + dream.audio.w * 0.08,\n        1.0 + dream.audio.z * 0.05,\n        1.0 + dream.audio.w * 0.11,\n      );\n    return color;\n  }\n\n  fn finishNeutralColor(accumulated: vec3f) -> vec3f {\n    var color = accumulated;\n    color /= NUM_LAYERS;\n    color *= vec3f(2.0, 1.0, 2.0);\n    color = pow(color, vec3f(0.5));\n    return color;\n  }\n\n  fn sampleDynamicColor(uv: vec2f, screenUv: vec2f, sceneTime: f32) -> vec3f {\n    let input = resolveDynamicCoreInput(uv, screenUv, sceneTime);\n    return finishDynamicColor(accumulateCore(input.uv, input.layerShift, sceneTime));\n  }\n\n  fn sampleNeutralColor(uv: vec2f, sceneTime: f32) -> vec3f {\n    return finishNeutralColor(accumulateCore(uv, 0.0, sceneTime));\n  }\n\n  fn resolveJournalFieldUv(uv: vec2f) -> vec2f {\n    return uv + vec2f(-0.03675, 0.08715) * dream.playback.w;\n  }\n\n  fn gradeJournalField(color: vec3f, screenUv: vec2f) -> vec3f {\n    let pageY = clamp(0.5 - screenUv.y, 0.0, 1.0);\n    let topGrade = vec3f(1.040, 0.841, 0.951);\n    let middleGrade = vec3f(1.018, 1.097, 0.972);\n    let bottomGrade = vec3f(1.000, 1.060, 1.000);\n    let upperGrade = mix(topGrade, middleGrade, smoothstep(0.12, 0.52, pageY));\n    let grade = mix(upperGrade, bottomGrade, smoothstep(0.55, 0.78, pageY));\n    let upperCorrection = mix(\n      vec3f(1.0, 0.94, 0.966),\n      vec3f(1.0),\n      smoothstep(0.58, 0.80, pageY),\n    );\n    let upperBias = mix(\n      vec3f(2.2, 7.4, 1.1) / 255.0,\n      vec3f(0.0),\n      smoothstep(0.58, 0.82, pageY),\n    );\n    let gradedColor = color * grade * upperCorrection + upperBias;\n    let readableAlpha = smoothstep(0.38, 0.566, pageY) * 0.18\n      + smoothstep(0.566, 1.0, pageY) * 0.60;\n    let readableMix = smoothstep(0.566, 1.0, pageY);\n    let readableColor = mix(\n      vec3f(1.0, 16.0, 10.0) / 255.0,\n      vec3f(1.0, 36.0, 16.0) / 255.0,\n      readableMix,\n    );\n    let journalColor = mix(gradedColor, readableColor, readableAlpha);\n    return mix(color, journalColor, dream.playback.w);\n  }\n\n  fn resolveScreenUv(position: vec4f) -> vec2f {\n    let fragmentCoordinate = vec2f(position.x, dream.resolution.y - position.y);\n    return (fragmentCoordinate - dream.resolution * 0.5) / dream.resolution.y;\n  }\n\n  fn resolveFullSphereGeometry(position: vec4f) -> SphereGeometry {\n    let screenUv = resolveScreenUv(position);\n    let baseMorph = dream.morphs.x * dream.morphs.x * (3.0 - 2.0 * dream.morphs.x);\n    let calendarMorph = dream.composition.x * dream.composition.x\n      * (3.0 - 2.0 * dream.composition.x);\n    let layoutMorph = max(calendarMorph, dream.composition.w);\n    let morph = max(baseMorph, calendarMorph);\n    let pulseAmplitude = dream.fluidSurfacePulse.x;\n    let pulseProgress = dream.fluidSurfacePulse.w;\n    let pulseDelta = screenUv - dream.fluidSurfacePulse.yz;\n    let pulseDistance = length(pulseDelta);\n    let pulseEnvelope = exp(-pulseDistance * 2.8) * pulseAmplitude;\n    let pulseWave = sin(pulseDistance * 26.0 - pulseProgress * 13.0) * pulseEnvelope;\n    let sceneTime = mix(dream.time, dream.moonTime, morph) + pulseEnvelope * 0.24;\n    let cameraMorph = dream.morphs.y * dream.morphs.y * (3.0 - 2.0 * dream.morphs.y);\n    let positionMorph = dream.morphs.z * dream.morphs.z * (3.0 - 2.0 * dream.morphs.z);\n    let aspect = dream.resolution.x / dream.resolution.y;\n    let coverRadius = length(vec2f(aspect * 0.5, 0.5)) + 0.045;\n    let centeredRadius = min(0.36, aspect * 0.42);\n    let wideAspect = smoothstep(0.72, 1.45, aspect);\n    let monumentalRadius = mix(\n      0.68,\n      0.76,\n      wideAspect,\n    );\n    var targetRadius = mix(centeredRadius, monumentalRadius, cameraMorph);\n    targetRadius *= mix(1.0, dream.playback.x, dream.morphs.w);\n    targetRadius = mix(targetRadius, dream.calendarGeometry.z, layoutMorph);\n    let sphereRadius = mix(coverRadius, targetRadius, morph);\n    let baseSphereCenter = vec2f(\n      mix(0.26, 0.27, wideAspect),\n      mix(0.50, 0.38, wideAspect),\n    ) * positionMorph * baseMorph;\n    let sphereCenter = mix(baseSphereCenter, dream.calendarGeometry.xy, layoutMorph);\n    let spherePoint = (screenUv - sphereCenter) / sphereRadius;\n    let sphereDistance = length(spherePoint);\n    let sphereZ = sqrt(max(0.0001, 1.0 - dot(spherePoint, spherePoint)));\n    var sphereUv = vec2f(\n      atan2(spherePoint.x, sphereZ) / PI,\n      asin(clamp(spherePoint.y, -1.0, 1.0)) / PI,\n    );\n    sphereUv.x += sceneTime * 0.012;\n    sphereUv += normalize(pulseDelta + vec2f(0.0001)) * pulseWave * 0.024;\n    let uv = mix(screenUv, sphereUv * 1.42, morph);\n    let edgeWidth = 2.2 / max(1.0, dream.resolution.y * sphereRadius);\n    let sphereMask = 1.0 - smoothstep(\n      1.0 - edgeWidth,\n      1.0 + edgeWidth,\n      sphereDistance,\n    );\n    return SphereGeometry(\n      screenUv,\n      spherePoint,\n      sphereDistance,\n      sphereZ,\n      sphereRadius,\n      sphereMask,\n      sceneTime,\n      uv,\n      morph,\n    );\n  }\n\n  fn resolveStableSphereGeometry(position: vec4f) -> SphereGeometry {\n    let screenUv = resolveScreenUv(position);\n    let morph = 1.0;\n    let pulseAmplitude = dream.fluidSurfacePulse.x;\n    let pulseProgress = dream.fluidSurfacePulse.w;\n    let pulseDelta = screenUv - dream.fluidSurfacePulse.yz;\n    let pulseDistance = length(pulseDelta);\n    let pulseEnvelope = exp(-pulseDistance * 2.8) * pulseAmplitude;\n    let pulseWave = sin(pulseDistance * 26.0 - pulseProgress * 13.0) * pulseEnvelope;\n    let sceneTime = mix(dream.time, dream.moonTime, morph) + pulseEnvelope * 0.24;\n    let cameraMorph = dream.morphs.y * dream.morphs.y * (3.0 - 2.0 * dream.morphs.y);\n    let positionMorph = dream.morphs.z * dream.morphs.z * (3.0 - 2.0 * dream.morphs.z);\n    let calendarMorph = dream.composition.x * dream.composition.x\n      * (3.0 - 2.0 * dream.composition.x);\n    let layoutMorph = max(calendarMorph, dream.composition.w);\n    let aspect = dream.resolution.x / dream.resolution.y;\n    let centeredRadius = min(0.36, aspect * 0.42);\n    let wideAspect = smoothstep(0.72, 1.45, aspect);\n    let monumentalRadius = mix(\n      0.68,\n      0.76,\n      wideAspect,\n    );\n    var targetRadius = mix(centeredRadius, monumentalRadius, cameraMorph);\n    targetRadius *= mix(1.0, dream.playback.x, dream.morphs.w);\n    targetRadius = mix(targetRadius, dream.calendarGeometry.z, layoutMorph);\n    let sphereRadius = mix(0.0, targetRadius, morph);\n    let baseSphereCenter = vec2f(\n      mix(0.26, 0.27, wideAspect),\n      mix(0.50, 0.38, wideAspect),\n    ) * positionMorph;\n    let sphereCenter = mix(baseSphereCenter, dream.calendarGeometry.xy, layoutMorph);\n    let spherePoint = (screenUv - sphereCenter) / sphereRadius;\n    let sphereDistance = length(spherePoint);\n    let sphereZ = sqrt(max(0.0001, 1.0 - dot(spherePoint, spherePoint)));\n    var sphereUv = vec2f(\n      atan2(spherePoint.x, sphereZ) / PI,\n      asin(clamp(spherePoint.y, -1.0, 1.0)) / PI,\n    );\n    sphereUv.x += sceneTime * 0.012;\n    sphereUv += normalize(pulseDelta + vec2f(0.0001)) * pulseWave * 0.024;\n    let uv = mix(screenUv, sphereUv * 1.42, morph);\n    let edgeWidth = 2.2 / max(1.0, dream.resolution.y * sphereRadius);\n    let sphereMask = 1.0 - smoothstep(\n      1.0 - edgeWidth,\n      1.0 + edgeWidth,\n      sphereDistance,\n    );\n    return SphereGeometry(\n      screenUv,\n      spherePoint,\n      sphereDistance,\n      sphereZ,\n      sphereRadius,\n      sphereMask,\n      sceneTime,\n      uv,\n      morph,\n    );\n  }\n\n  fn composeSphereColor(initialColor: vec3f, geometry: SphereGeometry) -> vec4f {\n    var color = initialColor;\n    let sphereNormal = normalize(vec3f(geometry.spherePoint, geometry.sphereZ));\n    let lightDirection = normalize(vec3f(-0.62, 0.42, 0.72));\n    let diffuse = max(0.0, dot(sphereNormal, lightDirection));\n    let backLight = pow(max(0.0, dot(sphereNormal, -lightDirection)), 2.0) * 0.08;\n    let sphereLight = 0.16 + diffuse * 0.92 + backLight;\n    let fresnel = pow(max(0.0, 1.0 - geometry.sphereZ), 2.4);\n    color *= mix(1.0, sphereLight, geometry.morph);\n    color *= mix(1.0, geometry.sphereMask, geometry.morph);\n\n    let halo = exp(-abs(geometry.sphereDistance - 1.0) * 25.0) * geometry.morph;\n    color += vec3f(0.46, 0.66, 1.0)\n      * (halo * 0.105 + fresnel * geometry.sphereMask * geometry.morph * 0.075);\n    return vec4f(\n      color,\n      mix(1.0, geometry.sphereMask, max(dream.morphs.w, dream.composition.x)),\n    );\n  }\n\n  fn renderFullDynamic(position: vec4f) -> vec4f {\n    let geometry = resolveFullSphereGeometry(position);\n    let morph = geometry.morph;\n    if (dream.playback.y == 1.0 && morph == 1.0\n      && geometry.sphereMask == 0.0) {\n      return composeSphereColor(vec3f(0.0), geometry);\n    }\n    let fieldColor = gradeJournalField(\n      sampleDynamicColor(\n        resolveJournalFieldUv(geometry.uv),\n        geometry.screenUv,\n        geometry.sceneTime,\n      ),\n      geometry.screenUv,\n    );\n    return composeSphereColor(fieldColor, geometry);\n  }\n\n  fn renderFullNeutral(position: vec4f) -> vec4f {\n    let geometry = resolveFullSphereGeometry(position);\n    let morph = geometry.morph;\n    let fieldColor = gradeJournalField(\n      sampleNeutralColor(resolveJournalFieldUv(geometry.uv), geometry.sceneTime),\n      geometry.screenUv,\n    );\n    return composeSphereColor(fieldColor, geometry);\n  }\n\n  fn renderFieldDynamic(position: vec4f) -> vec4f {\n    let screenUv = resolveScreenUv(position);\n    let morph = 0.0;\n    let sceneTime = mix(dream.time, dream.moonTime, morph);\n    let uv = resolveJournalFieldUv(mix(screenUv, vec2f(0.0), morph));\n    return vec4f(gradeJournalField(sampleDynamicColor(uv, screenUv, sceneTime), screenUv), 1.0);\n  }\n\n  fn renderFieldNeutral(position: vec4f) -> vec4f {\n    let screenUv = resolveScreenUv(position);\n    let morph = 0.0;\n    let sceneTime = mix(dream.time, dream.moonTime, morph);\n    let uv = resolveJournalFieldUv(mix(screenUv, vec2f(0.0), morph));\n    return vec4f(gradeJournalField(sampleNeutralColor(uv, sceneTime), screenUv), 1.0);\n  }\n\n  fn renderSphereDynamic(position: vec4f) -> vec4f {\n    let geometry = resolveStableSphereGeometry(position);\n    return composeSphereColor(\n      sampleDynamicColor(geometry.uv, geometry.screenUv, geometry.sceneTime),\n      geometry,\n    );\n  }\n\n  fn renderSphereNeutral(position: vec4f) -> vec4f {\n    let geometry = resolveStableSphereGeometry(position);\n    return composeSphereColor(sampleNeutralColor(geometry.uv, geometry.sceneTime), geometry);\n  }\n\n  @fragment\n  fn fragmentMain(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    return renderFullDynamic(position);\n  }\n\n  @fragment\n  fn fragmentFull(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    return renderFullDynamic(position);\n  }\n\n  @fragment\n  fn fragmentField(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    return renderFieldDynamic(position);\n  }\n\n  @fragment\n  fn fragmentSphere(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    return renderSphereDynamic(position);\n  }\n\n  @fragment\n  fn fragmentNeutralFull(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    return renderFullNeutral(position);\n  }\n\n  @fragment\n  fn fragmentNeutralField(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    return renderFieldNeutral(position);\n  }\n\n  @fragment\n  fn fragmentNeutralSphere(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    return renderSphereNeutral(position);\n  }\n\n  @fragment\n  fn fragmentPresentOnly(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    let uv = position.xy / max(dream.resolution, vec2f(1.0));\n    return vec4f(uv, 0.25, 1.0);\n  }\n\n  @fragment\n  fn fragmentCoreOnly(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    let screenUv = resolveScreenUv(position);\n    return vec4f(sampleDynamicColor(screenUv, screenUv, dream.time), 1.0);\n  }\n\n  @fragment\n  fn fragmentSphereOnly(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    return composeSphereColor(vec3f(0.0), resolveStableSphereGeometry(position));\n  }\n\n  @fragment\n  fn fragmentNonfinite(@builtin(position) position: vec4f) -> @location(0) vec4f {\n    let color = renderFullDynamic(position);\n    let finite = all(abs(color) <= vec4f(3.402823e38));\n    return select(vec4f(1.0, 0.0, 0.0, 1.0), vec4f(0.0, 0.0, 0.0, 1.0), finite);\n  }\n";
/* Gift's full WGSL is embedded above this host by the source-preserving port.
 * Audio ownership stays in PlaybackService. This module owns visual resources only. */
(() => {
  const clamp = (value, low, high) => Math.min(high, Math.max(low, value));
  const delta = (seconds) => clamp(seconds, 0, .1);
  function geometry(width, height) {
    width = Math.max(1, width); height = Math.max(1, height);
    const wide = clamp((width / height - .72) / (1.45 - .72), 0, 1);
    const blend = wide * wide * (3 - 2 * wide);
    const cx = .26 + (.27 - .26) * blend;
    const cy = .5 + (.38 - .5) * blend;
    const radius = .68 + (.76 - .68) * blend;
    const x = width * .5 + cx * height, y = height * .5 - cy * height;
    return { x, y, r: radius * height, centerX: x, centerY: y,
      diameter: radius * height * 2, cx, cy, radius };
  }
  function orientationFrame(from, to, elapsed, reduced = false) {
    const progress = reduced ? 1 : 1 - (1 - clamp(elapsed / 820, 0, 1)) ** 4;
    const mix = (key) => from[key] + (to[key] - from[key]) * progress;
    const x = mix('x'), y = mix('y'), r = mix('r');
    return { ...to, x, y, r, centerX: x, centerY: y, diameter: r * 2 };
  }
  function playbackScale(current, playing, seconds) {
    const target = playing ? 1 : .84;
    const next = current + (target - current) * (1 - Math.exp(-4.6 * delta(seconds)));
    return Math.abs(next - target) <= .0001 ? target : next;
  }
  function pulseFrame(elapsed, reduced = false) {
    const progress = reduced ? 1 : clamp(elapsed / 900, 0, 1);
    return { progress, amplitude: progress === 0 || progress === 1 ? 0 :
      Math.sin(Math.min(1, progress / .24) * Math.PI * .5) * (1 - progress) ** 1.35 * 1.85 };
  }
  function canvasSize(width, height, dpr = 1, resolutionScale = 1) {
    width = Math.max(1, width); height = Math.max(1, height);
    let ratio = Math.min(clamp(dpr || 1, 1, 2) * 1.5, Math.sqrt(1500000 / (width * height)));
    let w = Math.max(1, Math.round(width * ratio)), h = Math.max(1, Math.round(height * ratio));
    if (w * h > 1500000) {
      const correction = Math.sqrt(1500000 / (w * h));
      w = Math.max(1, Math.floor(w * correction)); h = Math.max(1, Math.floor(h * correction));
    }
    const tier = clamp(resolutionScale, .5, 1);
    return { width: Math.max(1, Math.round(w * tier)), height: Math.max(1, Math.round(h * tier)),
      pixelRatio: Number((ratio * tier).toFixed(3)) };
  }
  function packUniforms(target, { width, height, cssWidth, cssHeight, clock, scale, moon, pulse }) {
    target.fill(0);
    target.set([width, height, clock, clock]);
    if (pulse) target.set([pulse.amplitude, pulse.x, pulse.y, pulse.progress], 16);
    target.set([1, 1, 1, 1], 20);
    target.set([scale, 1, 23, 0], 24);
    // Gift's orientation override carries one authoritative DOM/GPU center.
    target.set([0, 0, 0, 1], 28);
    target.set([(moon.x - cssWidth * .5) / cssHeight,
      (cssHeight * .5 - moon.y) / cssHeight, moon.r * scale / cssHeight, 0], 32);
    return target;
  }
  function create(canvas, options = {}) {
    const view = canvas.ownerDocument.defaultView;
    const reduced = view.matchMedia('(prefers-reduced-motion: reduce)');
    let state = { playing: false, visible: true, enabled: true, scrubbing: false, progress: 0 };
    let gpu = null, pending = null, epoch = 0, frame = 0, lastTime = 0, destroyed = false;
    let clock = options.initialClock ?? 0, scale = .84, pulse = null, layout = null;
    let width = Math.max(1, canvas.clientWidth || view.innerWidth);
    let height = Math.max(1, canvas.clientHeight || view.innerHeight);
    let moon = geometry(width, height), status = 'initializing', detail = null;
    let frames = 0, completedFrames = 0, firstPresented = false, recoveries = 0, compileMs = null;
    let featureLevel = null, adapterVendor = null;
    const uniforms = new Float32Array(36);
    const active = () => !destroyed && state.visible && !canvas.ownerDocument.hidden;
    function report(next, extra = null) {
      status = next; detail = extra;
      canvas.dataset.renderer = next;
      options.onStatus?.(next, extra);
    }
    function schedule() {
      if (!active() || frame) return;
      // Coalesce state changes while the GPU owns the current canvas texture.
      // A slow GLES backend must not accumulate a new texture/upload each RAF.
      if (gpu?.inFlight) { gpu.needsFrame = true; return; }
      frame = view.requestAnimationFrame(draw);
    }
    function release(next = 'suspended') {
      epoch++;
      pending = null;
      const old = gpu; gpu = null; firstPresented = false;
      featureLevel = null; adapterVendor = null;
      old?.uniform.destroy(); old?.context.unconfigure(); old?.device.destroy();
      lastTime = 0;
      report(next);
    }
    async function initialize() {
      if (gpu || pending || destroyed || !state.enabled || !active()) return pending;
      if (!view.navigator.gpu) {
        report('unavailable', { code: 'unsupported', message: 'WebGPU is unavailable in this WebView.' });
        return;
      }
      const token = ++epoch;
      const valid = () => token === epoch && !destroyed && state.enabled;
      featureLevel = null; adapterVendor = null;
      report('initializing');
      const work = (async () => {
        let failure;
        for (let attempt = 0; attempt < 2 && valid(); attempt++) {
          let device = null, context = null, uniform = null;
          try {
            const started = performance.now();
            const adapter = await view.navigator.gpu.requestAdapter({ powerPreference: 'low-power' });
            if (!valid()) return;
            if (!adapter) throw new Error('WebGPU did not provide an adapter.');
            featureLevel = 'core'; adapterVendor = adapter.info?.vendor || null;
            device = await adapter.requestDevice();
            if (!valid()) { device.destroy(); return; }
            const module = device.createShaderModule({ label: 'Gift original WGSL', code: globalThis.GIFT_DREAM_SHADER });
            const messages = await module.getCompilationInfo();
            const errors = messages.messages.filter((item) => item.type === 'error');
            if (errors.length) throw new Error(errors.map((item) => `${item.lineNum}:${item.linePos} ${item.message}`).join('\n'));
            const format = view.navigator.gpu.getPreferredCanvasFormat();
            const pipeline = await device.createRenderPipelineAsync({
              layout: 'auto', vertex: { module, entryPoint: 'vertexMain' },
              fragment: { module, entryPoint: 'fragmentFull', constants: { EXPERIMENT_VARIANT: 0 }, targets: [{ format }] },
              primitive: { topology: 'triangle-list', cullMode: 'none' },
            });
            if (!valid()) { device.destroy(); return; }
            uniform = device.createBuffer({ size: 144, usage: GPUBufferUsage.UNIFORM | GPUBufferUsage.COPY_DST });
            const bindGroup = device.createBindGroup({ layout: pipeline.getBindGroupLayout(0),
              entries: [{ binding: 0, resource: { buffer: uniform } }] });
            context = canvas.getContext('webgpu');
            if (!context) throw new Error('Unable to create a WebGPU canvas.');
            context.configure({ device, format, alphaMode: 'premultiplied', colorSpace: 'srgb' });
            gpu = { device, context, uniform, bindGroup, pipeline, token, inFlight: false, needsFrame: false };
            compileMs = performance.now() - started;
            device.addEventListener('uncapturederror', (event) => {
              if (!valid()) return;
              release('unavailable');
              report('unavailable', { code: 'runtime-failed', message: event.error.message });
            });
            device.lost.then((info) => {
              if (!valid()) return;
              release('unavailable');
              report('unavailable', { code: 'device-lost', message: info.message || 'WebGPU device was lost.' });
              if (recoveries++ < 1 && state.enabled && active()) void initialize();
            });
            lastTime = 0; schedule();
            return;
          } catch (error) {
            uniform?.destroy(); context?.unconfigure(); device?.destroy(); failure = error;
          }
        }
        if (valid()) report('unavailable', { code: 'initialization-failed', message: String(failure?.message || failure) });
      })();
      pending = work;
      try { await work; } finally { if (pending === work) pending = null; }
    }
    function draw(now) {
      frame = 0;
      if (!active()) { lastTime = 0; return; }
      const seconds = lastTime ? delta((now - lastTime) / 1000) : 0;
      lastTime = now;
      if (state.enabled) {
        if (state.scrubbing) clock = clamp(state.progress, 0, 1) * 36;
        else if (state.playing && !reduced.matches) clock += seconds * .18;
        scale = reduced.matches ? state.playing ? 1 : .84 : playbackScale(scale, state.playing, seconds);
      }
      if (layout) {
        moon = orientationFrame(layout.from, layout.to, now - layout.start, reduced.matches);
        if (reduced.matches || now - layout.start >= 820) layout = null;
        options.onGeometry?.(moon);
      }
      let livePulse = null;
      if (pulse) {
        livePulse = { ...pulse, ...pulseFrame(now - pulse.started, reduced.matches) };
        if (livePulse.progress >= 1) pulse = null;
      }
      if (gpu && state.enabled) {
        try {
          const size = canvasSize(width, height, view.devicePixelRatio, options.resolutionScale ?? 1);
          if (canvas.width !== size.width) canvas.width = size.width;
          if (canvas.height !== size.height) canvas.height = size.height;
          packUniforms(uniforms, { ...size, cssWidth: width, cssHeight: height, clock, scale, moon, pulse: livePulse });
          gpu.device.queue.writeBuffer(gpu.uniform, 0, uniforms);
          const encoder = gpu.device.createCommandEncoder();
          const pass = encoder.beginRenderPass({ colorAttachments: [{
            view: gpu.context.getCurrentTexture().createView(), clearValue: { r: 0, g: 0, b: 0, a: 0 },
            loadOp: 'clear', storeOp: 'store' }] });
          pass.setPipeline(gpu.pipeline); pass.setBindGroup(0, gpu.bindGroup); pass.draw(3); pass.end();
          const submitted = gpu;
          submitted.inFlight = true; submitted.needsFrame = false;
          submitted.device.queue.submit([encoder.finish()]); frames++;
          void submitted.device.queue.onSubmittedWorkDone().then(() => {
            if (gpu !== submitted || destroyed) return;
            submitted.inFlight = false; completedFrames++;
            if (!firstPresented) {
              firstPresented = true;
              report('webgpu', { compileMs }); options.onFirstFrame?.();
            }
            if (submitted.needsFrame) schedule();
          }).catch((error) => {
            if (gpu !== submitted || destroyed) return;
            release('unavailable');
            report('unavailable', { code: 'runtime-failed', message: String(error?.message || error) });
          });
        } catch (error) {
          release('unavailable');
          report('unavailable', { code: 'runtime-failed', message: String(error?.message || error) });
        }
      }
      const moving = Math.abs(scale - (state.playing ? 1 : .84)) > .0001;
      if (layout || (gpu && state.enabled && (!reduced.matches && (state.playing || moving || pulse)))) schedule();
    }
    function resize() {
      const nextWidth = Math.max(1, canvas.clientWidth || view.innerWidth);
      const nextHeight = Math.max(1, canvas.clientHeight || view.innerHeight);
      if (width === nextWidth && height === nextHeight) return;
      width = nextWidth; height = nextHeight;
      const next = geometry(width, height);
      layout = { from: moon, to: next, start: performance.now() };
      if (reduced.matches) { moon = next; layout = null; options.onGeometry?.(moon); }
      schedule();
    }
    function setState(next) {
      const previous = state; state = { ...state, ...next };
      const changed = previous.playing !== state.playing || previous.visible !== state.visible ||
        previous.enabled !== state.enabled || previous.scrubbing !== state.scrubbing ||
        (state.scrubbing && previous.progress !== state.progress);
      if (!state.visible) { view.cancelAnimationFrame(frame); frame = 0; lastTime = 0; pulse = null; }
      if (!state.enabled && previous.enabled) release();
      if (state.enabled && active() && !gpu && (!previous.enabled || !previous.visible)) {
        recoveries = 0; void initialize();
      }
      if (state.scrubbing) clock = clamp(state.progress, 0, 1) * 36;
      // Native MediaSession reports keep arriving while paused. Their progress
      // is not a visual clock and must not resubmit the same frozen GPU frame.
      if (changed && active()) schedule();
    }
    function visibility() {
      if (!active()) { view.cancelAnimationFrame(frame); frame = 0; lastTime = 0; pulse = null; }
      else { if (state.enabled && !gpu) void initialize(); schedule(); }
    }
    const motionChange = () => { lastTime = 0; schedule(); };
    view.addEventListener('resize', resize);
    canvas.ownerDocument.addEventListener('visibilitychange', visibility);
    reduced.addEventListener('change', motionChange);
    options.onGeometry?.(moon);
    void initialize();
    return Object.freeze({ setState, resize,
      pulse(x, y) {
        if (!state.enabled || !active() || reduced.matches) return;
        pulse = { x: (x - width * .5) / height, y: (height * .5 - y) / height, started: performance.now() };
        schedule();
      },
      snapshot: () => ({ state: { ...state }, geometry: { ...moon }, clock, playbackScale: scale,
        frames, completedFrames, inFlight: gpu?.inFlight ? 1 : 0,
        status, detail, compileMs, featureLevel, adapterVendor, uniform: Array.from(uniforms) }),
      destroy() {
        if (destroyed) return;
        destroyed = true; view.cancelAnimationFrame(frame); frame = 0;
        view.removeEventListener('resize', resize);
        canvas.ownerDocument.removeEventListener('visibilitychange', visibility);
        reduced.removeEventListener('change', motionChange);
        release('destroyed');
      },
    });
  }
  globalThis.GiftRenderer = Object.freeze({ create, geometry, orientationFrame, playbackScale,
    pulseFrame, canvasSize, packUniforms });
})();
