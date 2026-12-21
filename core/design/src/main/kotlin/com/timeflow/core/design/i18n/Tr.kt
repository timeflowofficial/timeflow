package com.timeflow.core.design.i18n

import androidx.compose.runtime.Composable
import com.timeflow.core.design.theme.LocalAppLanguage
import com.timeflow.domain.model.AppLanguage

@Composable
fun tr(en: String, si: String): String =
    if (LocalAppLanguage.current == AppLanguage.SI) si else en
