package com.smartisanos.sidebar.toparea.music.core

fun blurArgb(
    pixels: IntArray,
    width: Int,
    height: Int,
    radius: Int,
    passes: Int,
): IntArray {
    require(width > 0 && height > 0)
    require(pixels.size == width * height)
    require(radius >= 0)
    require(passes >= 0)
    if (radius == 0 || passes == 0 || pixels.isEmpty()) return pixels.copyOf()

    var source = pixels.copyOf()
    var destination = IntArray(pixels.size)
    val diameter = radius * 2 + 1
    val samples = diameter * diameter

    repeat(passes) {
        for (y in 0 until height) {
            for (x in 0 until width) {
                var alpha = 0L
                var red = 0L
                var green = 0L
                var blue = 0L
                for (sampleY in y - radius..y + radius) {
                    val row = sampleY.coerceIn(0, height - 1) * width
                    for (sampleX in x - radius..x + radius) {
                        val color = source[row + sampleX.coerceIn(0, width - 1)]
                        alpha += color ushr 24 and 0xFF
                        red += color ushr 16 and 0xFF
                        green += color ushr 8 and 0xFF
                        blue += color and 0xFF
                    }
                }
                destination[y * width + x] =
                    ((alpha / samples).toInt() shl 24) or
                    ((red / samples).toInt() shl 16) or
                    ((green / samples).toInt() shl 8) or
                    (blue / samples).toInt()
            }
        }
        val previousSource = source
        source = destination
        destination = previousSource
    }
    return source
}
