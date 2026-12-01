package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.model.MasjidBranchType
import com.example.ui.components.MasjidRegistrationForm
import com.example.ui.components.TopBarLanguageToggleButton
import com.example.ui.theme.Emerald800
import com.example.ui.theme.PureWhite

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegistrationScreen(
    selectedLanguage: AppLanguage = AppLanguage.ENGLISH,
    onToggleEnglishArabic: () -> Unit = {},
    onNavigateBack: () -> Unit,
    onSubmitRegistration: (
        applicantEmail: String,
        name: String,
        address: String,
        stateName: String,
        district: String,
        city: String,
        pinCode: String,
        lat: Double,
        lng: Double,
        estYear: Int,
        imamName: String,
        imamPhone: String,
        chairmanName: String,
        treasurerName: String,
        committeeCount: Int,
        landAreaSqFt: Int,
        hallCapacity: Int,
        floors: Int,
        hasWudu: Boolean,
        hasToilets: Boolean,
        hasElectricity: Boolean,
        hasWater: Boolean,
        condition: String,
        regDocRef: String,
        openingBalance: Double,
        country: String,
        branchType: MasjidBranchType
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("registration_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.backToLogin
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = strings.registrationScreenTitle,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.registrationScreenSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = PureWhite.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                actions = {
                    TopBarLanguageToggleButton(
                        selectedLanguage = selectedLanguage,
                        onToggleEnglishArabic = onToggleEnglishArabic,
                        testTag = "registration_en_ar_toggle"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Emerald800,
                    titleContentColor = PureWhite,
                    navigationIconContentColor = PureWhite
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .widthIn(max = 640.dp)
                    .align(Alignment.TopCenter)
                    .padding(16.dp)
            ) {
                MasjidRegistrationForm(
                    submitButtonLabel = "Submit & Open Branch Dashboard",
                    submitButtonTestTag = "onboarding_register_submit_button",
                    onCancel = onNavigateBack,
                    onValidSubmit = onSubmitRegistration
                )
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}
