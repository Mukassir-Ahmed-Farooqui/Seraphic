package app.seraphic.ui

import androidx.compose.ui.graphics.vector.ImageVector

object I {
    val search: ImageVector by lazy { strokeIcon("search", "M4.0,11.0a7.0,7.0 0 1,0 14.0,0a7.0,7.0 0 1,0 -14.0,0 M0 0 m20 20-3.5-3.5") }
    val phone: ImageVector by lazy { strokeIcon("phone", "M5 4h4l2 5-2.5 1.5a11 11 0 0 0 5 5L15 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 6a2 2 0 0 1 2-2") }
    val camera: ImageVector by lazy { strokeIcon("camera", "M4 8h3l2-3h6l2 3h3v11H4z M8.5,13.0a3.5,3.5 0 1,0 7.0,0a3.5,3.5 0 1,0 -7.0,0") }
    val minus: ImageVector by lazy { strokeIcon("minus", "M5 12h14") }
    val plus: ImageVector by lazy { strokeIcon("plus", "M12 5v14M5 12h14") }
    val check: ImageVector by lazy { strokeIcon("check", "M0 0 m5 12.5 4.5 4.5L19 7.5") }
    val right: ImageVector by lazy { strokeIcon("right", "M0 0 m9 6 6 6-6 6") }
    val left: ImageVector by lazy { strokeIcon("left", "M0 0 m15 6-6 6 6 6") }
    val down: ImageVector by lazy { strokeIcon("down", "M0 0 m6 9 6 6 6-6") }
    val lock: ImageVector by lazy { strokeIcon("lock", "M7.0,11.0h10.0a2.0,2.0 0 0 1 2.0,2.0v6.0a2.0,2.0 0 0 1 -2.0,2.0h-10.0a2.0,2.0 0 0 1 -2.0,-2.0v-6.0a2.0,2.0 0 0 1 2.0,-2.0z M8 11V8a4 4 0 0 1 8 0v3") }
    val clock: ImageVector by lazy { strokeIcon("clock", "M3.0,12.0a9.0,9.0 0 1,0 18.0,0a9.0,9.0 0 1,0 -18.0,0 M12 7v5l3 2") }
    val moon: ImageVector by lazy { strokeIcon("moon", "M20 14.5A8 8 0 1 1 9.5 4a6.5 6.5 0 0 0 10.5 10.5") }
    val sun: ImageVector by lazy { strokeIcon("sun", "M8.0,12.0a4.0,4.0 0 1,0 8.0,0a4.0,4.0 0 1,0 -8.0,0 M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4") }
    val cloud: ImageVector by lazy { strokeIcon("cloud", "M7 18a4.5 4.5 0 0 1-.5-9 6 6 0 0 1 11.5 1.5A4 4 0 0 1 17.5 18z") }
    val bell: ImageVector by lazy { strokeIcon("bell", "M6 16V11a6 6 0 0 1 12 0v5l1.5 2h-15z M10 20a2 2 0 0 0 4 0") }
    val belloff: ImageVector by lazy { strokeIcon("belloff", "M6 16V11a6 6 0 0 1 9-5.2M18 11v5l1.5 2H8 M10 20a2 2 0 0 0 4 0M3 3l18 18") }
    val settings: ImageVector by lazy { strokeIcon("settings", "M9.0,12.0a3.0,3.0 0 1,0 6.0,0a3.0,3.0 0 1,0 -6.0,0 M19.4 15a1.7 1.7 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.7 1.7 0 0 0-1.8-.3 1.7 1.7 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.1a1.7 1.7 0 0 0-1.1-1.5 1.7 1.7 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.7 1.7 0 0 0 .3-1.8 1.7 1.7 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.1a1.7 1.7 0 0 0 1.5-1.1 1.7 1.7 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.7 1.7 0 0 0 1.8.3H9a1.7 1.7 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.1a1.7 1.7 0 0 0 1 1.5 1.7 1.7 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.7 1.7 0 0 0-.3 1.8V9a1.7 1.7 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.1a1.7 1.7 0 0 0-1.5 1z") }
    val play: ImageVector by lazy { strokeIcon("play", "M7 5v14l11-7z") }
    val pause: ImageVector by lazy { strokeIcon("pause", "M8 5v14M16 5v14") }
    val next: ImageVector by lazy { strokeIcon("next", "M0 0 m6 5 9 7-9 7zM18 5v14") }
    val prev: ImageVector by lazy { strokeIcon("prev", "M0 0 m18 5-9 7 9 7zM6 5v14") }
    val cal: ImageVector by lazy { strokeIcon("cal", "M6.0,5.0h12.0a2.0,2.0 0 0 1 2.0,2.0v12.0a2.0,2.0 0 0 1 -2.0,2.0h-12.0a2.0,2.0 0 0 1 -2.0,-2.0v-12.0a2.0,2.0 0 0 1 2.0,-2.0z M4 10h16M9 3v4M15 3v4") }
    val x: ImageVector by lazy { strokeIcon("x", "M6 6l12 12M18 6 6 18") }
    val shield: ImageVector by lazy { strokeIcon("shield", "M12 3 5 6v6c0 4.5 3 7.5 7 9 4-1.5 7-4.5 7-9V6z") }
    val eyeoff: ImageVector by lazy { strokeIcon("eyeoff", "M3 3l18 18M10.6 6.1A9.8 9.8 0 0 1 12 6c5 0 9 6 9 6a17 17 0 0 1-2.6 3.2M6.6 6.6A17 17 0 0 0 3 12s4 6 9 6a9 9 0 0 0 4.4-1.1 M9.9 9.9a3 3 0 0 0 4.2 4.2") }
    val user: ImageVector by lazy { strokeIcon("user", "M8.0,8.0a4.0,4.0 0 1,0 8.0,0a4.0,4.0 0 1,0 -8.0,0 M4 21a8 8 0 0 1 16 0") }
    val users: ImageVector by lazy { strokeIcon("users", "M5.5,8.0a3.5,3.5 0 1,0 7.0,0a3.5,3.5 0 1,0 -7.0,0 M2.5 20a6.5 6.5 0 0 1 13 0M16 4.5a3.5 3.5 0 0 1 0 7M18 14a6 6 0 0 1 3.5 6") }
    val timer: ImageVector by lazy { strokeIcon("timer", "M4.0,13.0a8.0,8.0 0 1,0 16.0,0a8.0,8.0 0 1,0 -16.0,0 M12 9v4l2 2M9 2h6") }
    val globe: ImageVector by lazy { strokeIcon("globe", "M3.0,12.0a9.0,9.0 0 1,0 18.0,0a9.0,9.0 0 1,0 -18.0,0 M3 12h18M12 3a14 14 0 0 1 0 18M12 3a14 14 0 0 0 0 18") }
    val layers: ImageVector by lazy { strokeIcon("layers", "M0 0 m12 3 9 5-9 5-9-5z M0 0 m3 13 9 5 9-5") }
    val card: ImageVector by lazy { strokeIcon("card", "M5.0,6.0h14.0a2.0,2.0 0 0 1 2.0,2.0v9.0a2.0,2.0 0 0 1 -2.0,2.0h-14.0a2.0,2.0 0 0 1 -2.0,-2.0v-9.0a2.0,2.0 0 0 1 2.0,-2.0z M3 10h18") }
    val barcode: ImageVector by lazy { strokeIcon("barcode", "M4 6v12M7 6v12M10 6v12M14 6v12M17 6v12M20 6v12") }
    val grip: ImageVector by lazy { strokeIcon("grip", "M8.0,7.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0 M14.0,7.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0 M8.0,12.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0 M14.0,12.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0 M8.0,17.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0 M14.0,17.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0") }
    val edit: ImageVector by lazy { strokeIcon("edit", "M4 20h4L19 9l-4-4L4 16z") }
    val trash: ImageVector by lazy { strokeIcon("trash", "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3") }
    val folder: ImageVector by lazy { strokeIcon("folder", "M3 6h6l2 2h10v11H3z") }
    val type: ImageVector by lazy { strokeIcon("type", "M5 6V4h14v2M12 4v16M9 20h6") }
    val palette: ImageVector by lazy { strokeIcon("palette", "M12 3a9 9 0 1 0 0 18c1.5 0 2-1 2-2s-1-1.5-1-2.5S14 15 15 15h2a4 4 0 0 0 4-4c0-4.5-4-8-9-8 M6.5,11.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0 M9.0,7.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0 M14.0,7.5a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0") }
    val chart: ImageVector by lazy { strokeIcon("chart", "M4 20V10M10 20V4M16 20v-7M22 20H2") }
    val zap: ImageVector by lazy { strokeIcon("zap", "M13 2 4 14h7l-1 8 9-12h-7z") }
    val wind: ImageVector by lazy { strokeIcon("wind", "M3 8h11a3 3 0 1 0-3-3M3 12h16a3 3 0 1 1-3 3M3 16h7") }
    val video: ImageVector by lazy { strokeIcon("video", "M5.0,6.0h9.0a2.0,2.0 0 0 1 2.0,2.0v8.0a2.0,2.0 0 0 1 -2.0,2.0h-9.0a2.0,2.0 0 0 1 -2.0,-2.0v-8.0a2.0,2.0 0 0 1 2.0,-2.0z M0 0 m16 10 5-3v10l-5-3z") }
    val scroll: ImageVector by lazy { strokeIcon("scroll", "M12 3v18M7 8l5-5 5 5M7 16l5 5 5-5") }
    val grid: ImageVector by lazy { strokeIcon("grid", "M5.0,4.0h4.0a1.0,1.0 0 0 1 1.0,1.0v4.0a1.0,1.0 0 0 1 -1.0,1.0h-4.0a1.0,1.0 0 0 1 -1.0,-1.0v-4.0a1.0,1.0 0 0 1 1.0,-1.0z M15.0,4.0h4.0a1.0,1.0 0 0 1 1.0,1.0v4.0a1.0,1.0 0 0 1 -1.0,1.0h-4.0a1.0,1.0 0 0 1 -1.0,-1.0v-4.0a1.0,1.0 0 0 1 1.0,-1.0z M5.0,14.0h4.0a1.0,1.0 0 0 1 1.0,1.0v4.0a1.0,1.0 0 0 1 -1.0,1.0h-4.0a1.0,1.0 0 0 1 -1.0,-1.0v-4.0a1.0,1.0 0 0 1 1.0,-1.0z M15.0,14.0h4.0a1.0,1.0 0 0 1 1.0,1.0v4.0a1.0,1.0 0 0 1 -1.0,1.0h-4.0a1.0,1.0 0 0 1 -1.0,-1.0v-4.0a1.0,1.0 0 0 1 1.0,-1.0z") }
    val msg: ImageVector by lazy { strokeIcon("msg", "M4 5h16v11H9l-5 4z") }
    val heart: ImageVector by lazy { strokeIcon("heart", "M12 20s-7-4.5-7-10a4 4 0 0 1 7-2.6A4 4 0 0 1 19 10c0 5.5-7 10-7 10") }
    val send: ImageVector by lazy { strokeIcon("send", "M0 0 m4 12 16-8-6 16-2.5-6.5z") }
    val bookmark: ImageVector by lazy { strokeIcon("bookmark", "M6 3h12v18l-6-4-6 4z") }
    val dots: ImageVector by lazy { strokeIcon("dots", "M4.0,12.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0 M11.0,12.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0 M18.0,12.0a1.0,1.0 0 1,0 2.0,0a1.0,1.0 0 1,0 -2.0,0") }
    val feather: ImageVector by lazy { strokeIcon("feather", "M20 4c-8 0-14 6-14 14v2h2c8 0 14-6 14-14V4zM16 8 4 20") }
    val key: ImageVector by lazy { strokeIcon("key", "M4.0,15.0a4.0,4.0 0 1,0 8.0,0a4.0,4.0 0 1,0 -8.0,0 M0 0 m11 12 9-9M17 6l3 3") }
    val download: ImageVector by lazy { strokeIcon("download", "M12 4v11M7 10l5 5 5-5M5 20h14") }
    val info: ImageVector by lazy { strokeIcon("info", "M3.0,12.0a9.0,9.0 0 1,0 18.0,0a9.0,9.0 0 1,0 -18.0,0 M12 11v5M12 8h.01") }
    val leaf: ImageVector by lazy { strokeIcon("leaf", "M5 19c0-9 6-14 15-14 0 9-5 15-14 15M5 19l8-8") }
    val book: ImageVector by lazy { strokeIcon("book", "M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2z M4 19V5") }
    val pin: ImageVector by lazy { strokeIcon("pin", "M12 21s-6-6-6-11a6 6 0 0 1 12 0c0 5-6 11-6 11 M10.0,10.0a2.0,2.0 0 1,0 4.0,0a2.0,2.0 0 1,0 -4.0,0") }
    val mic: ImageVector by lazy { strokeIcon("mic", "M12.0,3.0h0.0a3.0,3.0 0 0 1 3.0,3.0v5.0a3.0,3.0 0 0 1 -3.0,3.0h-0.0a3.0,3.0 0 0 1 -3.0,-3.0v-5.0a3.0,3.0 0 0 1 3.0,-3.0z M5 11a7 7 0 0 0 14 0M12 18v3") }
    val qr: ImageVector by lazy { strokeIcon("qr", "M4.0,4.0h6.0v6.0h-6.0z M14.0,4.0h6.0v6.0h-6.0z M4.0,14.0h6.0v6.0h-6.0z M14 14h3v3M20 14v6h-6") }
    val refresh: ImageVector by lazy { strokeIcon("refresh", "M20 12a8 8 0 1 1-2.3-5.7L20 8M20 3v5h-5") }
    val battery: ImageVector by lazy { strokeIcon("battery", "M4.0,7.0h14.0a2.0,2.0 0 0 1 2.0,2.0v6.0a2.0,2.0 0 0 1 -2.0,2.0h-14.0a2.0,2.0 0 0 1 -2.0,-2.0v-6.0a2.0,2.0 0 0 1 2.0,-2.0z M22 11v2") }
}
