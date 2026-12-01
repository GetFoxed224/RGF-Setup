package com.example.sdcardautoloadforandroidsetup.data

/** Finds things in a picture of the screen, for apps whose screen can't be read any other way. */
object ScreenFind {
    /** Something is on it: not one flat colour (a black or blank screen). */
    fun drawn(w: Int, h: Int, pixel: (x: Int, y: Int) -> Int): Boolean {
        val seen = HashSet<Int>()
        for (y in h / 20 until h step maxOf(1, h / 60)) for (x in 0 until w step maxOf(1, w / 80)) seen.add(pixel(x, y) and 0xf0f0f0)
        return seen.size >= 4
    }

    /** The centre of the biggest blue button that isn't in the top right corner (Flycast: Add Game Folder, not Settings), or null. */
    fun bigButton(w: Int, h: Int, pixel: (x: Int, y: Int) -> Int): Pair<Int, Int>? {
        val step = maxOf(2, minOf(w, h) / 270)
        val cols = w / step; val rows = h / step
        if (cols < 10 || rows < 10) return null
        val blue = BooleanArray(cols * rows) { i ->
            val p = pixel((i % cols) * step, (i / cols) * step)
            val r = (p shr 16) and 0xff; val g = (p shr 8) and 0xff; val b = p and 0xff
            b >= 80 && b - r >= 40 && b - g >= 20
        }
        var best: IntArray? = null; var bestArea = 0
        val stack = ArrayDeque<Int>()
        for (start in blue.indices) {
            if (!blue[start]) continue
            blue[start] = false; stack.add(start)
            var l = cols; var r = -1; var t = rows; var b = -1; var n = 0
            while (stack.isNotEmpty()) {
                val i = stack.removeLast(); val x = i % cols; val y = i / cols
                n++; l = minOf(l, x); r = maxOf(r, x); t = minOf(t, y); b = maxOf(b, y)
                if (x > 0 && blue[i - 1]) { blue[i - 1] = false; stack.add(i - 1) }
                if (x < cols - 1 && blue[i + 1]) { blue[i + 1] = false; stack.add(i + 1) }
                if (y > 0 && blue[i - cols]) { blue[i - cols] = false; stack.add(i - cols) }
                if (y < rows - 1 && blue[i + cols]) { blue[i + cols] = false; stack.add(i + cols) }
            }
            val bw = r - l + 1; val bh = b - t + 1
            val corner = r > cols * 0.85 && t < rows * 0.15
            if (corner || bw < cols * 0.08 || bw > cols * 0.75 || bh < rows * 0.02 || bh > rows * 0.25 || n < bw * bh * 0.5 || bw < bh * 2) continue
            if (n > bestArea) { bestArea = n; best = intArrayOf((l + r + 1) * step / 2, (t + b + 1) * step / 2) }
        }
        return best?.let { it[0] to it[1] }
    }
}
