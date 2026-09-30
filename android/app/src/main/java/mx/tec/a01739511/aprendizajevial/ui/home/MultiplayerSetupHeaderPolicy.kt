package mx.tec.a01739511.aprendizajevial.ui.home

import mx.tec.a01739511.aprendizajevial.core.animation.AnimationProfile
import mx.tec.a01739511.aprendizajevial.core.animation.AnimationTokens
import mx.tec.a01739511.aprendizajevial.core.animation.ResolvedAnimation

/** Public, deterministic contract for the shared multiplayer setup header. */
data class MultiplayerSetupHeaderTransition(
    val titleAreaIsStable: Boolean,
    val animatesLayout: Boolean,
    val keepsChromeVisible: Boolean,
    val animation: ResolvedAnimation
)

fun multiplayerSetupHeaderTransitionSpec(
    profile: AnimationProfile
): MultiplayerSetupHeaderTransition = MultiplayerSetupHeaderTransition(
    titleAreaIsStable = true,
    animatesLayout = false,
    keepsChromeVisible = true,
    animation = profile.resolve(AnimationTokens.ContentFadeIn)
)
