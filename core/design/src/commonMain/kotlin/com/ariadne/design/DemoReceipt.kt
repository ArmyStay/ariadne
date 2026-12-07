package com.ariadne.design

public enum class DemoReceipt {
    CAFE,
    SHOE,
    KIOSK,
    PIEROGI,
    MUSEUM,
    ;

    public val photoPath: String get() = "demo:photo:$name"

    public companion object {
        public fun fromPhotoPath(path: String): DemoReceipt? = entries.firstOrNull { it.photoPath == path }
    }
}
