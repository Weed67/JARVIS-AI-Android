
@Composable
private fun H2Logo() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val c = center
                val r = size.minDimension / 2f
                val hex = Path()
                for (i in 0..5) {
                    val a = (PI / 3.0 * i - PI / 2.0).toFloat()
                    val x = c.x + cos(a) * r * 0.62f
                    val y = c.y + sin(a) * r * 0.62f
                    if (i == 0) hex.moveTo(x, y) else hex.lineTo(x, y)
                }
                hex.close()
                drawPath(hex, H2Cyan, style = Stroke(2.5f))
                for (i in 0 until 6) {
                    drawArc(
                        H2Cyan.copy(alpha = 0.8f), i * 60f + 8f, 44f, false,
                        Offset(c.x - r * 0.95f, c.y - r * 0.95f),
                        Size(r * 1.9f, r * 1.9f),
                        style = Stroke(3f, cap = StrokeCap.Round)
                    )
                }
            }
            Text("J", color = H2Cyan, fontSize = 22.sp, fontWeight = FontWeight.Light)
        }
        Text("JARVIS SYSTEMS", color = H2Dim, fontSize = 9.sp, letterSpacing = 3.sp)
    }
}
