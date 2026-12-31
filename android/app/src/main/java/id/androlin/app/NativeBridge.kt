package id.androlin.app

object NativeBridge {
    init { System.loadLibrary("androlin") }
    external fun coreInfo(): String
    external fun init(databasePath: String): String
    external fun request(json: String): String
    external fun shutdown()
    external fun removeRootfs(path: String): String
    external fun installRootfs(archive: String, sums: String, name: String, dest: String): String
}
