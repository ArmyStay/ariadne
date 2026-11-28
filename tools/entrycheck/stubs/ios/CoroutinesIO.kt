package kotlinx.coroutines

/** Native exposes IO as an extension; the JVM compile-only harness has a member. */
@Suppress("EXTENSION_SHADOWED_BY_MEMBER")
val Dispatchers.IO: CoroutineDispatcher get() = Dispatchers.IO
