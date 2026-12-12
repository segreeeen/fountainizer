
rootProject.name = "fountainizer"
include("fountainizer-parser-fountain")
include("fountainizer-api")
include("fountainizer-plugin-api")
include("fountainizer-plugin-api-fx")
include("fountainizer-printer-pdf")
include("fountainizer-printer-html")
include("fountainizer-printer-json")
include("fountainizer-gui-simplegui")
include("fountainizer-gui-editorui")
include("fountainizer-service-ui")

// The Gradle plugin for plugins (plugin spec, 4.2): a build of its own, published with the rest
includeBuild("fountainizer-gradle-plugin")
