package com.example.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.security.BiometricCapability
import com.example.ui.util.pressScaleEffect
import androidx.compose.ui.res.stringResource
import com.example.R

private val AutoLockOptions = listOf(0 to "فوراً", 1 to "1 دقیقه", 5 to "5 دقیقه", 15 to "15 دقیقه")

/**
 * App lock, auto-lock timeout, screenshot protection. The lock can only be switched on when
 * the device can actually authenticate (biometric or screen lock); otherwise it would be a
 * setting that silently does nothing.
 */
@Composable
internal fun SecuritySettingsSection(
    capability: BiometricCapability,
    isLockEnabled: Boolean,
    autoLockTimeoutMinutes: Int,
    isSecureScreenEnabled: Boolean,
    onLockEnabledChange: (Boolean) -> Unit,
    onAutoLockTimeoutChange: (Int) -> Unit,
    onSecureScreenChange: (Boolean) -> Unit,
    onLockNow: () -> Unit,
    onTestAuthentication: () -> Unit
) {
    SettingsSection(title = stringResource(R.string.security_settings_04)) {
        SettingsSwitchRow(
            title = stringResource(R.string.security_settings_05),
            description = when (capability) {
                BiometricCapability.AVAILABLE -> stringResource(R.string.security_settings_08)
                BiometricCapability.NONE_ENROLLED -> stringResource(R.string.security_settings_09)
                BiometricCapability.NOT_SUPPORTED -> stringResource(R.string.security_settings_10)
            },
            checked = isLockEnabled && capability == BiometricCapability.AVAILABLE,
            enabled = capability == BiometricCapability.AVAILABLE,
            onCheckedChange = onLockEnabledChange,
            leading = {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        )

        HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

        // Screenshot protection is independent of the lock, so it is always available.
        SettingsSwitchRow(
            title = stringResource(R.string.security_settings_06),
            description = stringResource(R.string.security_settings_07),
            checked = isSecureScreenEnabled,
            onCheckedChange = onSecureScreenChange
        )

        if (isLockEnabled && capability == BiometricCapability.AVAILABLE) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            Text(
                text = stringResource(R.string.security_settings_01),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AutoLockOptions.forEach { (minutes, label) ->
                    val isSelected = autoLockTimeoutMinutes == minutes
                    FilterChip(
                        selected = isSelected,
                        onClick = { onAutoLockTimeoutChange(minutes) },
                        label = { Text(com.example.calendar.PersianText.toPersianDigits(label), fontSize = 11.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                        modifier = Modifier.weight(1f).pressScaleEffect(0.95f)
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onLockNow,
                    modifier = Modifier.weight(1f).pressScaleEffect(0.95f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.security_settings_02), fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = onTestAuthentication,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.security_settings_03), fontSize = 12.sp)
                }
            }
        }
    }
}
