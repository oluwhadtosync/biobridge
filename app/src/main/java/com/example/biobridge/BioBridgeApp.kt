package com.example.biobridge

import android.app.Application
import android.content.Context
import android.util.Log
import com.example.biobridge.data.ai.CloudExercisePlannerService
import com.example.biobridge.data.ai.HybridBioBridgeRouter
import com.example.biobridge.data.ai.MorningReadinessGatekeeperService
import com.example.biobridge.data.ai.OnDevicePrivacyFirewallService
import com.example.biobridge.data.ai.PendingPlanQueueCoordinator
import com.example.biobridge.data.local.LocalHealthVaultRepository
import com.example.biobridge.data.network.ConnectivityObserver
import com.example.biobridge.data.remote.AuthRepository
import com.example.biobridge.data.remote.FirestorePlanRepository
import com.example.biobridge.data.remote.RemoteConfigManager
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BioBridgeApp : Application() {
    private val tag = "BioBridgeApp"
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    lateinit var connectivityObserver: ConnectivityObserver
        private set
    lateinit var authRepository: AuthRepository
        private set
    lateinit var remoteConfigManager: RemoteConfigManager
        private set
    lateinit var localVaultRepository: LocalHealthVaultRepository
        private set
    lateinit var firestorePlanRepository: FirestorePlanRepository
        private set
    lateinit var hybridRouter: HybridBioBridgeRouter
        private set
    lateinit var privacyFirewallService: OnDevicePrivacyFirewallService
        private set
    lateinit var readinessGatekeeperService: MorningReadinessGatekeeperService
        private set
    lateinit var cloudPlannerService: CloudExercisePlannerService
        private set
    lateinit var diagnosticsService: com.example.biobridge.data.ai.FirebaseDiagnosticsService
        private set
    lateinit var queueCoordinator: PendingPlanQueueCoordinator
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        // 1. Initialize Firebase Core & App Check
        try {
            FirebaseApp.initializeApp(this)
            initAppCheck()
        } catch (e: Exception) {
            Log.w(tag, "Firebase initialization notice: ${e.message}")
        }

        // 2. Instantiate Architecture Services
        connectivityObserver = ConnectivityObserver(this)
        authRepository = AuthRepository()
        remoteConfigManager = RemoteConfigManager()
        localVaultRepository = LocalHealthVaultRepository(this)
        firestorePlanRepository = FirestorePlanRepository(authRepository)
        hybridRouter = HybridBioBridgeRouter(this)
        privacyFirewallService = OnDevicePrivacyFirewallService(hybridRouter)
        readinessGatekeeperService = MorningReadinessGatekeeperService(hybridRouter)
        cloudPlannerService = CloudExercisePlannerService(hybridRouter)
        diagnosticsService = com.example.biobridge.data.ai.FirebaseDiagnosticsService(this)

        queueCoordinator = PendingPlanQueueCoordinator(
            localVault = localVaultRepository,
            cloudPlanner = cloudPlannerService,
            firestorePlanRepo = firestorePlanRepository,
            connectivityObserver = connectivityObserver,
            scope = appScope
        )
        queueCoordinator.startObserving()

        // 3. Silent Anonymous Auth (Guest Mode) on launch, Remote Config fetch & Background Cloud Model Resolution
        appScope.launch(Dispatchers.IO) {
            authRepository.ensureAuthenticated()
            remoteConfigManager.forceFetchAndActivate()
            try {
                hybridRouter.resolveActiveCloudModel(remoteConfigManager.configState.value.cloudModelName)
            } catch (e: Exception) {
                Log.w(tag, "Background cloud model resolution note: ${e.message}")
            }
            connectivityObserver.isOnlineEffective.collect { online ->
                if (online && authRepository.currentUser.value == null) {
                    authRepository.ensureAuthenticated()
                }
                if (online) {
                    remoteConfigManager.forceFetchAndActivate()
                }
            }
        }
    }

    private fun initAppCheck() {
        try {
            val appCheck = FirebaseAppCheck.getInstance()
            if (BuildConfig.DEBUG) {
                val preconfiguredSecret = BuildConfig.FIREBASE_APPCHECK_DEBUG_SECRET
                Log.d("AppCheck", "Preconfigured App Check debug secret used: ${preconfiguredSecret.isNotBlank()}")
                if (preconfiguredSecret.isNotBlank()) {
                    val app = FirebaseApp.getInstance()
                    val prefsName = "com.google.firebase.appcheck.debug.store.${app.persistenceKey}"
                    val prefs = getSharedPreferences(prefsName, Context.MODE_PRIVATE)
                    if (prefs.getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null) == null) {
                        prefs.edit().putString("com.google.firebase.appcheck.debug.DEBUG_SECRET", preconfiguredSecret).apply()
                        Log.d("AppCheck", "Pre-configured App Check debug secret injected.")
                    }
                }
                appCheck.installAppCheckProviderFactory(
                    DebugAppCheckProviderFactory.getInstance()
                )
                Log.d("AppCheck", "DebugAppCheckProviderFactory installed for Hackathon testing.")
            } else {
                appCheck.installAppCheckProviderFactory(
                    PlayIntegrityAppCheckProviderFactory.getInstance()
                )
                Log.d("AppCheck", "PlayIntegrityAppCheckProviderFactory installed for release.")
            }
        } catch (e: Exception) {
            Log.w("AppCheck", "App Check initialization notice: ${e.message}")
        }
    }

    companion object {
        lateinit var instance: BioBridgeApp
            private set
    }
}
