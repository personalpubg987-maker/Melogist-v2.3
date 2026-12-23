package com.raza.melogist.shared.ui.settings

import androidx.compose.runtime.Composable

@Composable
actual fun rememberIosAppIconActions(onError: () -> Unit): IosAppIconActions = IosAppIconActions(emptyList(), null) {}
