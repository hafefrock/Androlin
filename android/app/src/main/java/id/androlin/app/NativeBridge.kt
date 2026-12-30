package id.androlin.app

object NativeBridge {
    init { System.loadLibrary("androlin") }
    external fun coreInfo(): String
}
