package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.auth.AuthService
import com.example.data.auth.attemptAutoSignIn
import com.example.data.auth.authStateFlow
import com.example.data.auth.onGoogleSignInClicked
import com.example.data.auth.signOutGoogle
import com.example.data.remote.FirestoreDesaRepository
import com.example.data.remote.PendingRegistration
import com.example.ui.components.DesaBottomBar
import com.example.ui.screens.*
import com.example.ui.theme.MyApplicationTheme
import com.example.util.NotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                DesaDigitalApp()
            }
        }
    }
}

@Composable
fun DesaDigitalApp() {
    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    // Request notification permission for Android 13+
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        NotificationHelper.createNotificationChannel(appContext)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permissionStatus = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            )
            if (permissionStatus != PackageManager.PERMISSION_GRANTED) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val firebaseUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var authScreen by remember { mutableStateOf("landing") }
    var authLoading by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var pendingRegistration by remember { mutableStateOf<PendingRegistration?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                authLoading = false
                authError = null
            },
            onUnauthenticated = {
                authLoading = false
            },
            scope = scope
        )
    }

    val activeUser = firebaseUser
    if (activeUser == null) {
        val triggerGoogleSignIn = {
            pendingRegistration = null
            authLoading = true
            authError = null
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    authLoading = false
                    authError = null
                },
                onAuthError = { msg ->
                    authLoading = false
                    authError = msg
                },
                scope = scope,
                onAuthCancelled = {
                    authLoading = false
                }
            )
        }

        val triggerPasswordLogin: (String, String) -> Unit = { identifier, password ->
            pendingRegistration = null
            authLoading = true
            authError = null
            scope.launch {
                val res = AuthService.signInWithIdentifierAndPassword(
                    context = context,
                    identifier = identifier,
                    password = password
                )
                res.onSuccess {
                    authLoading = false
                    authError = null
                }.onFailure { err ->
                    authLoading = false
                    authError = err.message ?: "Gagal masuk ke akun."
                }
            }
        }

        val triggerPasswordRegister: (PendingRegistration, String) -> Unit = { pending, password ->
            pendingRegistration = pending
            authLoading = true
            authError = null
            scope.launch {
                val res = AuthService.registerWithPhoneAndPassword(
                    fullName = pending.fullName,
                    phone = pending.phone,
                    password = password
                )
                res.onSuccess {
                    authLoading = false
                    authError = null
                }.onFailure { err ->
                    pendingRegistration = null
                    authLoading = false
                    authError = err.message ?: "Pendaftaran gagal."
                }
            }
        }

        when (authScreen) {
            "login" -> LoginScreen(
                onBack = {
                    authError = null
                    authScreen = "landing"
                },
                onNavigateToRegister = {
                    authError = null
                    authScreen = "register"
                },
                onPasswordLogin = triggerPasswordLogin,
                onGoogleSignIn = triggerGoogleSignIn,
                isLoading = authLoading,
                errorMessage = authError
            )

            "register" -> RegisterScreen(
                onBack = {
                    authError = null
                    authScreen = "landing"
                },
                onNavigateToLogin = {
                    authError = null
                    authScreen = "login"
                },
                onRegisterWithPassword = triggerPasswordRegister,
                onGoogleSignIn = triggerGoogleSignIn,
                isLoading = authLoading,
                externalError = authError
            )

            else -> LandingAuthScreen(
                onGoogleSignIn = triggerGoogleSignIn,
                onNavigateToLogin = {
                    authError = null
                    authScreen = "login"
                },
                onNavigateToRegister = {
                    authError = null
                    authScreen = "register"
                },
                isLoading = authLoading,
                errorMessage = authError
            )
        }
    } else {
        key(activeUser.uid) {
            AuthenticatedDesaContent(
                firebaseUser = activeUser,
                initialRegistration = pendingRegistration,
                onConsumeRegistration = {
                    pendingRegistration = null
                    authLoading = false
                    authError = null
                },
                onSignOut = {
                    pendingRegistration = null
                    signOutGoogle(credentialManager, scope) {
                        authScreen = "landing"
                        authError = null
                        authLoading = false
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedDesaContent(
    firebaseUser: FirebaseUser,
    initialRegistration: PendingRegistration?,
    onConsumeRegistration: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val appContext = context.applicationContext

    val viewModel: MainViewModel = viewModel(
        key = firebaseUser.uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val firestoreDb = FirebaseFirestore.getInstance(
                    app.getString(R.string.firestore_database_id)
                )
                val repo = FirestoreDesaRepository(firestoreDb)
                MainViewModel(
                    firestoreRepo = repo,
                    authUid = firebaseUser.uid,
                    authEmail = firebaseUser.email ?: "",
                    authEmailVerified = firebaseUser.isEmailVerified,
                    authDisplayName = firebaseUser.displayName ?: "",
                    authPhotoUrl = firebaseUser.photoUrl?.toString() ?: "",
                    pendingRegistration = initialRegistration,
                    onNotify = { title, message ->
                        NotificationHelper.sendNotification(
                            appContext,
                            (100..9999).random(),
                            title,
                            message
                        )
                    }
                )
            }
        }
    )

    LaunchedEffect(firebaseUser.uid) {
        onConsumeRegistration()
    }

    val uiError by viewModel.uiError.collectAsStateWithLifecycle()
    LaunchedEffect(uiError) {
        uiError?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.clearUiError()
        }
    }

    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val activeScreen by viewModel.activeScreen.collectAsStateWithLifecycle()
    val unreadNotifCount by viewModel.unreadNotifCount.collectAsStateWithLifecycle()

    val citizens by viewModel.citizens.collectAsStateWithLifecycle()
    val letters by viewModel.letters.collectAsStateWithLifecycle()
    val complaints by viewModel.complaints.collectAsStateWithLifecycle()
    val finances by viewModel.finances.collectAsStateWithLifecycle()
    val bills by viewModel.bills.collectAsStateWithLifecycle()
    val umkmList by viewModel.umkmList.collectAsStateWithLifecycle()
    val orphans by viewModel.orphans.collectAsStateWithLifecycle()
    val newsList by viewModel.newsList.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val users by viewModel.users.collectAsStateWithLifecycle()
    val allMessages by viewModel.allMessages.collectAsStateWithLifecycle()
    val bansosPrograms by viewModel.bansosPrograms.collectAsStateWithLifecycle()
    val selectedUser by viewModel.selectedUser.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()

    val showBottomBar = activeScreen != "detail_pengguna"

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            if (showBottomBar) {
                DesaBottomBar(
                    currentScreen = activeScreen,
                    unreadNotifCount = unreadNotifCount,
                    userAvatarUrl = currentUser.avatarUrl,
                    onNavigate = { target ->
                        viewModel.selectUser(null)
                        viewModel.selectComplaint(null)
                        viewModel.selectChatUser(null)
                        viewModel.navigateTo(target)
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else Dp(0f))
                .let {
                    if (showBottomBar) it.consumeWindowInsets(WindowInsets.navigationBars) else it
                }
        ) {
            when (activeScreen) {
                "beranda" -> HomeScreen(
                    currentUser = currentUser,
                    finances = finances,
                    newsList = newsList,
                    projects = projects,
                    onNavigate = { viewModel.navigateTo(it) },
                    onUserClick = { viewModel.openUserDetailByName(it) }
                )

                "pesan" -> ChatScreen(
                    viewModel = viewModel,
                    currentUser = currentUser,
                    onBack = { viewModel.navigateTo("beranda") },
                    onNewMessageClick = { viewModel.navigateTo("pesan_baru") },
                    onUserClick = { viewModel.openUserDetailByName(it) }
                )

                "pesan_baru" -> NewMessageScreen(
                    currentUser = currentUser,
                    users = users,
                    allMessages = allMessages,
                    onBack = { viewModel.navigateTo("pesan") },
                    onSelectRecipient = { recipient ->
                        viewModel.selectChatUser(recipient.fullName)
                        viewModel.navigateTo("pesan")
                    },
                    onUserClick = { viewModel.openUserDetail(it) }
                )

                "notifikasi" -> NotificationsScreen(
                    notifications = notifications,
                    onBack = { viewModel.navigateTo("beranda") },
                    onMarkAllAsRead = { viewModel.markAllNotificationsAsRead() },
                    onNotificationClick = { notif ->
                        when {
                            notif.type == "COMPLAINT" -> viewModel.openComplaintFromNotification(notif)
                            notif.type == "ROLE_CHANGE" || notif.title.equals("Hak Akses Diperbarui", ignoreCase = true) -> {
                                viewModel.openUserFromNotification(notif)
                            }
                            notif.type == "LETTER" -> {
                                viewModel.markNotificationAsRead(notif.id)
                                viewModel.navigateTo("surat")
                            }
                            notif.type == "ANNOUNCEMENT" -> {
                                viewModel.markNotificationAsRead(notif.id)
                                viewModel.navigateTo("pengumuman")
                            }
                            notif.type == "FINANCE" -> {
                                viewModel.markNotificationAsRead(notif.id)
                                viewModel.navigateTo("keuangan")
                            }
                            else -> {
                                viewModel.markNotificationAsRead(notif.id)
                                viewModel.navigateTo("beranda")
                            }
                        }
                    }
                )

                "profil" -> ProfileScreen(
                    currentUser = currentUser,
                    citizens = citizens,
                    complaints = complaints,
                    letters = letters,
                    onBack = { viewModel.closeProfile() },
                    onNavigate = { viewModel.navigateTo(it) },
                    onUpdateProfile = { name, username, phone, address ->
                        viewModel.updateProfile(
                            name = name,
                            username = username,
                            phone = phone,
                            address = address
                        )
                    },
                    onUpdateAvatar = { viewModel.updateAvatar(it) },
                    onLogout = onSignOut
                )

                "daftar_warga" -> CitizenListScreen(
                    citizens = citizens,
                    currentUser = currentUser,
                    onBack = { viewModel.navigateTo("beranda") },
                    onAddCitizen = { name, nik, noKk, addr, rt, rw, ratio, gender, birthInfo, occupation, religion, bansos ->
                        viewModel.addCitizen(name, nik, noKk, addr, rt, rw, ratio, gender, birthInfo, occupation, religion, bansos)
                    },
                    onUpdateCitizen = { citizen, name, nik, noKk, addr, rt, rw, ratio, gender, birthInfo, occupation, religion, bansos ->
                        viewModel.updateCitizen(citizen, name, nik, noKk, addr, rt, rw, ratio, gender, birthInfo, occupation, religion, bansos)
                    },
                    onDeleteCitizen = { viewModel.deleteCitizen(it) },
                    onSyncCloud = { viewModel.triggerCloudSync() },
                    syncStatus = syncStatus
                )

                "pengaduan" -> ComplaintsScreen(
                    viewModel = viewModel,
                    currentUser = currentUser,
                    complaints = complaints,
                    onBack = { viewModel.navigateTo("beranda") }
                )

                "surat" -> LettersScreen(
                    currentUser = currentUser,
                    letters = letters,
                    onBack = { viewModel.navigateTo("beranda") },
                    onSubmitLetter = { type, purpose -> viewModel.submitLetter(type, purpose) },
                    onUpdateLetterStatus = { letter, status, notes ->
                        viewModel.updateLetterStatus(letter, status, notes)
                    },
                    onDeleteLetter = { viewModel.deleteLetter(it) },
                    onUserClick = { viewModel.openUserDetailByName(it) }
                )

                "iuran" -> BillsScreen(
                    bills = bills,
                    currentUser = currentUser,
                    onBack = { viewModel.navigateTo("beranda") },
                    onPayBill = { viewModel.payBill(it) }
                )

                "keuangan" -> FinanceScreen(
                    currentUser = currentUser,
                    finances = finances,
                    onBack = { viewModel.navigateTo("beranda") },
                    onAddTransaction = { title, type, amount, category, notes ->
                        viewModel.addFinanceTransaction(title, type, amount, category, notes)
                    },
                    onDeleteTransaction = { viewModel.deleteFinance(it) },
                    onOpenTransparency = { viewModel.navigateTo("transparansi_keuangan") }
                )

                "transparansi_keuangan" -> FinancialTransparencyScreen(
                    finances = finances,
                    onBack = { viewModel.navigateTo("beranda") },
                    onOpenTransactions = { viewModel.navigateTo("keuangan") }
                )

                "umkm" -> UmkmScreen(
                    currentUser = currentUser,
                    umkmList = umkmList,
                    onBack = { viewModel.navigateTo("beranda") },
                    onAddUmkm = { title, category, seller, desc, price, phone ->
                        viewModel.addUmkmProduct(title, category, seller, desc, price, phone)
                    },
                    onDeleteUmkm = { viewModel.deleteUmkm(it) },
                    onUserClick = { viewModel.openUserDetailByName(it) }
                )

                "anak_yatim" -> OrphansScreen(
                    currentUser = currentUser,
                    orphans = orphans,
                    onBack = { viewModel.navigateTo("beranda") },
                    onAddOrphan = { name, age, edu, status, guardian, bansos ->
                        viewModel.addOrphan(name, age, edu, status, guardian, bansos)
                    },
                    onDeleteOrphan = { viewModel.deleteOrphan(it) }
                )

                "bansos" -> BansosScreen(
                    currentUser = currentUser,
                    bansosPrograms = bansosPrograms,
                    citizens = citizens,
                    orphans = orphans,
                    onBack = { viewModel.navigateTo("beranda") },
                    onAddProgram = { name, cat, amount, schedule, loc, status, quota, criteria, docs, desc ->
                        viewModel.addBansosProgram(name, cat, amount, schedule, loc, status, quota, criteria, docs, desc)
                    },
                    onUpdateStatus = { program, newStatus, newDisbursed ->
                        viewModel.updateBansosProgramStatus(program, newStatus, newDisbursed)
                    },
                    onDeleteProgram = { viewModel.deleteBansosProgram(it) },
                    onAskAdmin = {
                        val adminPartner = users.firstOrNull { isPrimaryAdmin(it) }?.fullName
                            ?: users.firstOrNull { it.role.equals("ADMIN", ignoreCase = true) }?.fullName
                            ?: "Admin"
                        viewModel.selectChatUser(adminPartner)
                        viewModel.navigateTo("pesan")
                    },
                    onRequestSktm = { viewModel.navigateTo("surat") },
                    onUserClick = { viewModel.openUserDetailByName(it) }
                )

                "pengumuman" -> NewsScreen(
                    currentUser = currentUser,
                    newsList = newsList,
                    onBack = { viewModel.navigateTo("beranda") },
                    onAddNews = { title, content, cat -> viewModel.addNews(title, content, cat) },
                    onDeleteNews = { viewModel.deleteNews(it) },
                    onUserClick = { viewModel.openUserDetailByName(it) }
                )

                "pengguna" -> UsersListScreen(
                    currentUser = currentUser,
                    users = users,
                    selectedUser = selectedUser,
                    citizens = citizens,
                    complaints = complaints,
                    letters = letters,
                    onSelectUser = { target ->
                        if (target != null && (target.uid == currentUser.uid || target.id == currentUser.id || target.fullName.equals(currentUser.fullName, ignoreCase = true))) {
                            viewModel.openUserDetail(target)
                        } else {
                            viewModel.selectUser(target)
                        }
                    },
                    onBack = {
                        viewModel.selectUser(null)
                        viewModel.navigateTo("beranda")
                    },
                    onChangeUserRole = { user, newRole -> viewModel.changeUserRole(user, newRole) },
                    onDeleteUser = { user -> viewModel.deleteUser(user) },
                    onStartChat = { targetUserName ->
                        viewModel.selectUser(null)
                        if (targetUserName.equals(currentUser.fullName, ignoreCase = true)) {
                            viewModel.selectChatUser(null)
                        } else {
                            viewModel.selectChatUser(targetUserName)
                        }
                        viewModel.navigateTo("pesan")
                    }
                )

                "detail_pengguna" -> {
                    val targetUser = selectedUser?.let { sel ->
                        users.firstOrNull { it.uid == sel.uid || it.id == sel.id } ?: sel
                    }
                    if (targetUser == null || targetUser.uid == currentUser.uid || targetUser.id == currentUser.id || targetUser.fullName.equals(currentUser.fullName, ignoreCase = true)) {
                        LaunchedEffect(Unit) {
                            viewModel.selectUser(null)
                            viewModel.navigateTo("profil")
                        }
                    } else {
                        UserDetailScreen(
                            user = targetUser,
                            currentUser = currentUser,
                            citizens = citizens,
                            complaints = complaints,
                            letters = letters,
                            onBack = { viewModel.closeUserDetail() },
                            onStartChat = { targetUserName ->
                                viewModel.selectUser(null)
                                if (targetUserName.equals(currentUser.fullName, ignoreCase = true)) {
                                    viewModel.selectChatUser(null)
                                } else {
                                    viewModel.selectChatUser(targetUserName)
                                }
                                viewModel.navigateTo("pesan")
                            },
                            onChangeUserRole = { user, newRole -> viewModel.changeUserRole(user, newRole) },
                            onDeleteUser = { user ->
                                viewModel.deleteUser(user)
                                viewModel.closeUserDetail()
                            }
                        )
                    }
                }

                "pembangunan" -> DevelopmentProjectsScreen(
                    currentUser = currentUser,
                    projects = projects,
                    onBack = { viewModel.navigateTo("beranda") },
                    onAddProject = { title, loc, budget, prog, status, target, funds ->
                        viewModel.addProject(title, loc, budget, prog, status, target, funds)
                    },
                    onUpdateProgress = { project, progress, status ->
                        viewModel.updateProjectProgress(project, progress, status)
                    }
                )

                else -> HomeScreen(
                    currentUser = currentUser,
                    finances = finances,
                    newsList = newsList,
                    projects = projects,
                    onNavigate = { viewModel.navigateTo(it) },
                    onUserClick = { viewModel.openUserDetailByName(it) }
                )
            }
        }
    }
}

@Composable
fun Greeting(name: String, modifier: Modifier = Modifier) {
    Text(text = "Hello $name!", modifier = modifier)
}

@Preview(showBackground = true)
@Composable
fun GreetingPreview() {
    MyApplicationTheme { Greeting("Android") }
}
