package mx.tec.a01739511.aprendizajevial.core.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque

/** Public navigation contract used by the application root and its tests. */
interface AppNavigator {
    val currentDestination: StateFlow<AppDestination>
    val currentRoute: StateFlow<AppRoute>

    fun navigate(destination: AppDestination)

    fun navigate(route: AppRoute)

    /** Replaces the visible route without adding another back-stack entry. */
    fun replaceCurrent(route: AppRoute): Boolean

    fun snapshot(): AppNavigationSnapshot

    fun back(): Boolean = false

    fun popToRoot(): Boolean = false
}

/** Immutable navigation state retained across activity recreation. */
data class AppNavigationSnapshot(
    val destination: AppDestination,
    val backStack: List<AppDestination>,
    val route: AppRoute? = null,
    val backStackRoutes: List<AppRoute> = emptyList()
)

/** Minimal state holder for immediate, typed navigation without a navigation library. */
class DefaultAppNavigator(
    initialDestination: AppDestination = AppDestination.HOME,
    initialBackStack: List<AppDestination> = emptyList(),
    initialRoute: AppRoute? = null,
    initialBackStackRoutes: List<AppRoute> = emptyList()
) : AppNavigator {
    constructor(snapshot: AppNavigationSnapshot) : this(
        initialDestination = snapshot.destination,
        initialBackStack = snapshot.backStack,
        initialRoute = snapshot.route,
        initialBackStackRoutes = snapshot.backStackRoutes
    )

    private val initialRoute = initialRoute
        ?: AppRoute.forDestination(initialDestination)
    private val destinationState = MutableStateFlow(this.initialRoute.destination)
    private val routeState = MutableStateFlow(this.initialRoute)
    private val backStackRoutes = ArrayDeque<AppRoute>(
        normalizedRouteBackStack(
            currentRoute = this.initialRoute,
            backStack = initialBackStack,
            typedBackStack = initialBackStackRoutes
        )
    )
    private val lock = Any()

    override val currentDestination: StateFlow<AppDestination> = destinationState.asStateFlow()
    override val currentRoute: StateFlow<AppRoute> = routeState.asStateFlow()

    override fun navigate(destination: AppDestination) {
        navigate(AppRoute.forDestination(destination))
    }

    override fun navigate(route: AppRoute) {
        synchronized(lock) {
            val currentRoute = routeState.value
            if (route == currentRoute) return
            if (route.destination == destinationState.value) {
                routeState.value = route
                return
            }

            backStackRoutes.addLast(currentRoute)
            routeState.value = route
            destinationState.value = route.destination
        }
    }

    override fun replaceCurrent(route: AppRoute): Boolean {
        synchronized(lock) {
            if (route == routeState.value) return false

            val previousRoute = backStackRoutes.lastOrNull()
            if (previousRoute?.destination == route.destination) {
                backStackRoutes.removeLast()
                routeState.value = previousRoute
                destinationState.value = previousRoute.destination
                return true
            }

            routeState.value = route
            destinationState.value = route.destination
            return true
        }
    }

    override fun snapshot(): AppNavigationSnapshot = synchronized(lock) {
        AppNavigationSnapshot(
            destination = destinationState.value,
            backStack = backStackRoutes.map { it.destination },
            route = routeState.value,
            backStackRoutes = backStackRoutes.toList()
        )
    }

    override fun back(): Boolean {
        synchronized(lock) {
            if (backStackRoutes.isEmpty()) return false

            val previousRoute = backStackRoutes.removeLast()
            routeState.value = previousRoute
            destinationState.value = previousRoute.destination
            return true
        }
    }

    override fun popToRoot(): Boolean {
        synchronized(lock) {
            val changed = destinationState.value != AppDestination.HOME || backStackRoutes.isNotEmpty()
            if (!changed) return false

            backStackRoutes.clear()
            routeState.value = AppRoute.Standard(AppDestination.HOME)
            destinationState.value = AppDestination.HOME
            return true
        }
    }

    private companion object {
        fun normalizedRouteBackStack(
            currentRoute: AppRoute,
            backStack: List<AppDestination>,
            typedBackStack: List<AppRoute>
        ): List<AppRoute> {
            val routes = if (typedBackStack.isNotEmpty()) {
                typedBackStack
            } else {
                backStack.map(AppRoute::forDestination)
            }
            if (currentRoute.destination == AppDestination.HOME ||
                routes.firstOrNull()?.destination == AppDestination.HOME
            ) {
                return routes
            }
            return listOf(AppRoute.Standard(AppDestination.HOME)) + routes
        }
    }
}
