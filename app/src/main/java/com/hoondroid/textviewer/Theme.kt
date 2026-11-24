package com.hoondroid.textviewer

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// 앱 색: 검정·흰색만 쓴다. 버튼·진행 표시·선택된 칩은 검정(어두운 화면에서는 흰색),
// 카드는 흰 바탕에 가는 테두리. 색은 폴더 아이콘(탐색기 노랑)과 경고에만 쓴다.

/** 파일 탐색기에서 흔히 보는 폴더 노랑 */
val FolderYellow = Color(0xFFFFC83D)
private val Ink = Color(0xFF0F0F0F)
private val Paper = Color(0xFFFFFFFF)

private val LightColors = lightColorScheme(
    primary = Ink,
    onPrimary = Paper,
    primaryContainer = Color(0xFFE5E5E5),
    onPrimaryContainer = Ink,
    secondary = Ink,
    onSecondary = Paper,
    secondaryContainer = Ink,              // 선택된 칩: 검정 바탕에 흰 글자
    onSecondaryContainer = Paper,
    tertiary = Color(0xFF606060),
    onTertiary = Paper,
    tertiaryContainer = Color(0xFFE5E5E5),
    onTertiaryContainer = Ink,
    background = Paper,
    onBackground = Ink,
    surface = Paper,
    onSurface = Ink,
    surfaceVariant = Color(0xFFF2F2F2),
    onSurfaceVariant = Color(0xFF606060),
    surfaceTint = Ink,
    outline = Color(0xFFC4C4C4),
    outlineVariant = Color(0xFFE5E5E5),
    surfaceContainerLowest = Paper,
    surfaceContainerLow = Color(0xFFF8F8F8),
    surfaceContainer = Color(0xFFF6F6F6),
    surfaceContainerHigh = Color(0xFFECECEC),
    surfaceContainerHighest = Color(0xFFE5E5E5),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF1F1F1),
    onPrimary = Ink,
    primaryContainer = Color(0xFF303030),
    onPrimaryContainer = Color(0xFFF1F1F1),
    secondary = Color(0xFFF1F1F1),
    onSecondary = Ink,
    secondaryContainer = Color(0xFFF1F1F1),  // 선택된 칩: 흰 바탕에 검정 글자
    onSecondaryContainer = Ink,
    tertiary = Color(0xFFAAAAAA),
    onTertiary = Ink,
    tertiaryContainer = Color(0xFF303030),
    onTertiaryContainer = Color(0xFFF1F1F1),
    background = Ink,
    onBackground = Color(0xFFF1F1F1),
    surface = Ink,
    onSurface = Color(0xFFF1F1F1),
    surfaceVariant = Color(0xFF272727),
    onSurfaceVariant = Color(0xFFAAAAAA),
    surfaceTint = Color(0xFFF1F1F1),
    outline = Color(0xFF4A4A4A),
    outlineVariant = Color(0xFF303030),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF181818),
    surfaceContainer = Color(0xFF212121),
    surfaceContainerHigh = Color(0xFF272727),
    surfaceContainerHighest = Color(0xFF303030),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors, content = content)
}

/** 막대의 지나가지 않은 부분은 옅은 회색으로 (기본값은 선택된 칩과 같은 검정이라 너무 무겁다) */
@Composable
fun appSliderColors() = SliderDefaults.colors(
    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)
