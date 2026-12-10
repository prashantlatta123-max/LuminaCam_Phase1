package com.luminacam.pro.model

enum class CameraMode(val label: String) {
    NIGHT("Night Vision"),
    VIDEO("Video"),
    PHOTO("Photo"),
    PORTRAIT("Portrait"),
    PRO("Pro"),
    MORE("More")
}

enum class FlashSetting(val label: String) {
    OFF("Off"),
    AUTO("Auto"),
    ON("On")
}

enum class TimerSetting(val seconds: Int, val label: String) {
    OFF(0, "Off"),
    THREE(3, "3s"),
    TEN(10, "10s")
}

enum class AspectRatioOption(val label: String, val ratio: Float) {
    RATIO_3_4("3:4", 3f / 4f),
    RATIO_9_16("9:16", 9f / 16f),
    RATIO_1_1("1:1", 1f)
}

enum class HdrMode(val label: String) {
    AUTO("HDR+ A"),
    ON("HDR+ ON"),
    OFF("HDR OFF")
}

enum class FocalLengthPreset(
    val mmLabel: String,
    val title: String,
    val defaultLens: ZeissBokehLens,
    val zoomFactor: Float
) {
    MM_23("23mm", "Landscape", ZeissBokehLens.DISTAGON, 1.0f),
    MM_35("35mm", "Street", ZeissBokehLens.B_SPEED, 1.4f),
    MM_50("50mm", "Classic", ZeissBokehLens.BIOTAR, 2.0f),
    MM_85("85mm", "Figure", ZeissBokehLens.SONNAR, 3.0f),
    MM_100("100mm", "Close-Up", ZeissBokehLens.PLANAR, 3.8f)
}

enum class ZeissBokehLens(val title: String, val subtitle: String, val category: String) {
    BIOTAR("ZEISS Biotar", "Swirly Cat's-Eye", "ZEISS"),
    B_SPEED("ZEISS B-Speed", "Curved Triangle", "ZEISS"),
    SONNAR("ZEISS Sonnar", "Creamy Round", "ZEISS"),
    PLANAR("ZEISS Planar", "Classic Oval", "ZEISS"),
    DISTAGON("ZEISS Distagon", "Hexagonal Soft", "ZEISS"),
    MIROTAR("ZEISS Mirotar", "X300 Mirror Donut", "ZEISS"),
    CINEMATIC("Cinematic", "Anamorphic 2.39:1", "ZEISS"),
    OCTAGON("Octagon DSLR", "8-Blade Natural", "Creative"),
    SOAP_BUBBLE("Soap Bubble", "Bright Rim", "Creative"),
    HEART("Heart", "Bokeh Flare", "Creative"),
    STAR("Star", "Bokeh Flare", "Creative"),
    DIAMOND("Diamond", "Bokeh Flare", "Creative"),
    SNOWFLAKE("Snowflake", "Winter Flare", "Creative")
}

enum class VivoColorStyle(val title: String, val group: String) {
    // ZEISS Core
    ZEISS_NATURAL("ZEISS Natural", "ZEISS"),
    VIVID("Vivid", "ZEISS"),
    TEXTURED("Textured", "ZEISS"),
    CLASSIC_BW("Classic B&W", "ZEISS"),
    // Vivo X300 Pro Artistic
    NEGATIVE_FILM("Negative Film", "X300"),
    POSITIVE_FILM("Positive Film", "X300"),
    CLEAR_BLUE("Clear Blue", "X300"),
    COLD_WHITE("Cold White", "X300"),
    FILM_STYLE("Film Style", "X300"),
    // Vivo X200 Film & CCD
    NEON_800T("Neon 800T", "X200"),
    COLD_FLASH_CCD("Cold Flash CCD", "X200"),
    WARM_FLASH_CCD("Warm Flash CCD", "X200"),
    FRESH_CC("Fresh (CC)", "X200"),
    VINTAGE_NC("Vintage (NC)", "X200"),
    CLEAR_NH("Clear (NH)", "X200"),
    // Indian Wedding & Night Festive
    WEDDING_PROSECCO("Wedding Prosecco", "Festive"),
    WEDDING_NEO_RETRO("Neo Retro", "Festive"),
    WEDDING_PASTELS("Pastels", "Festive"),
    FIREWORKS("Fireworks", "Festive"),
    BLACK_GOLD("Black & Gold", "Festive"),
    CYBERPUNK("Cyberpunk", "Festive"),
    // Four Seasons Offline Presets
    SPRING_FRESH("Spring Fresh", "Seasons"),
    SUMMER_GOLDEN("Summer Golden", "Seasons"),
    AUTUMN_WARM("Autumn Warm", "Seasons"),
    WINTER_COOL("Winter Cool", "Seasons")
}

enum class AuraFillMode(val label: String) {
    OFF("Off"),
    WARM("Warm Aura"),
    COOL("Cool Aura")
}

enum class PortraitPanelTab(val label: String) {
    NONE("None"),
    APERTURE("f/"),
    STYLE("Style"),
    LIGHT("Light"),
    RETOUCH("Retouch")
}

data class PortraitConfig(
    val focalLength: FocalLengthPreset = FocalLengthPreset.MM_50,
    val bokehLens: ZeissBokehLens = ZeissBokehLens.BIOTAR,
    val apertureFStop: Float = 1.4f, // 0.95f to 16.0f
    val cineFlareEnabled: Boolean = false,
    val colorStyle: VivoColorStyle = VivoColorStyle.ZEISS_NATURAL,
    val rawLighting: Boolean = true,
    val shadowTone: Float = 0.5f, // 0f..1f
    val auraFill: AuraFillMode = AuraFillMode.OFF,
    val retouchStrength: Int = 0 // 0..100, default Off
)

data class AppSettings(
    // AI SETTINGS
    val waitForPortraitLock: Boolean = true,
    val liveNotificationBar: Boolean = true,
    val modNetHairMatting: Boolean = true,
    val depthAnythingV2: Boolean = true,
    val defaultRawLighting: Boolean = true,
    // PHOTOS
    val hdrBurstFrames: Int = 5,
    val autoRawFallback: Boolean = true,
    val zeissWatermark: Boolean = true,
    val watermarkBrandName: String = "Lumina Cam",
    // CAPTURE SETTINGS
    val showGridLines: Boolean = true,
    val hapticOnSave: Boolean = true,
    val tapToFocus: Boolean = true,
    // SAVE SETTINGS
    val jpegQuality: Int = 96,
    val saveDngWhenAvailable: Boolean = false
)

data class ProcessingStatus(
    val isProcessing: Boolean = false,
    val progress: Int = 0, // 0..100
    val stageTitle: String = "",
    val modeLabel: String = ""
)

data class CameraHardwareDiagnostics(
    val deviceModel: String = "",
    val androidVersion: String = "",
    val hardwareLevel: String = "Checking...",
    val supportsRawSensor: Boolean = false,
    val rearCameraId: String = "0",
    val frontCameraId: String = "1",
    val ultraWideCameraId: String? = null,
    val totalRamGb: String = "",
    val activePipelineNote: String = ""
)
