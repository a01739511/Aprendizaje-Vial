package mx.tec.a01739511.aprendizajevial.core.runtime

import android.content.Intent

/**
 * Keeps test and diagnostic launch extras only in explicitly enabled builds.
 * The platform action and data remain available to normal Android launches.
 */
object ActivityLaunchIntentPolicy {
    fun sanitizeForBuild(intent: Intent, allowAppExtras: Boolean) {
        if (!allowAppExtras) {
            intent.replaceExtras(null)
        }
    }
}
