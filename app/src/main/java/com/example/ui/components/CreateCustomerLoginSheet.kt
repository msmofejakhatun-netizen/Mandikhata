package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.CreatedCustomerCredentials
import com.example.data.model.CustomerDto
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LocalMandiColors
import com.example.util.Formatters
import java.security.SecureRandom

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateCustomerLoginSheet(
    customer: CustomerDto,
    isCreating: Boolean,
    errorMessage: String?,
    createdCredentials: CreatedCustomerCredentials?,
    onDismiss: () -> Unit,
    onCreateLogin: (loginId: String, password: String) -> Unit
) {
    val context = LocalContext.current
    val mandiColors = LocalMandiColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val suggestedSlug = remember(customer.id) {
        customer.customerLoginId?.takeIf { it.isNotBlank() }
            ?: customer.name
                .lowercase()
                .filter { it.isLetterOrDigit() }
                .take(16)
                .ifBlank { "customer" }
    }

    var loginId by remember(customer.id) { mutableStateOf(suggestedSlug) }
    var password by remember(customer.id) { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(true) }

    val matchesCustomer = createdCredentials?.customerId == customer.id

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (matchesCustomer && createdCredentials != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = mandiColors.clearText,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Online Order ID Ready!",
                        style = MaterialTheme.typography.headlineSmall,
                        color = mandiColors.clearText
                    )
                }

                Text(
                    text = "${createdCredentials.customerName} ab is Login ID & Password se bina kisi rate/price ke sabji order bhej sakta hai.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = mandiColors.clearContainer,
                    border = BorderStroke(1.dp, mandiColors.clearText.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Login ID: ${createdCredentials.loginId}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = mandiColors.clearText
                        )
                        Text(
                            text = "Password: ${createdCredentials.password}",
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = mandiColors.clearText
                        )
                        if (createdCredentials.authEmail != createdCredentials.loginId) {
                            Text(
                                text = "Auth Email: ${createdCredentials.authEmail}",
                                style = MaterialTheme.typography.labelSmall,
                                color = mandiColors.clearText.copy(alpha = 0.8f)
                            )
                        }
                    }
                }

                if (createdCredentials.confirmationRequired) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = mandiColors.saleContainer,
                        border = BorderStroke(1.dp, mandiColors.saleText.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Note: Supabase Auth mein 'Confirm Email' ON hai. Instant customer login ke liye Dashboard -> Authentication -> Providers -> Email mein Confirm Email OFF karein.",
                            style = MaterialTheme.typography.bodySmall,
                            color = mandiColors.saleText,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        val msg = Formatters.buildCustomerLoginWhatsAppMessage(
                            customerName = createdCredentials.customerName,
                            loginId = createdCredentials.loginId,
                            password = createdCredentials.password
                        )
                        Formatters.shareOnWhatsAppOrChooser(context, createdCredentials.customerPhone, msg)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = mandiColors.whatsappBg,
                        contentColor = mandiColors.whatsappOnBg
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("share_customer_login_whatsapp_button")
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Share Login on WhatsApp (1-Tap)")
                }

                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Done")
                }
            } else {
                Text(
                    text = "Create Online Order ID",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${customer.name} ke liye login ID aur password banayein. Customer sirf sabji list & quantity dekhega (koi rate/price nahi).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = mandiColors.dueContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, mandiColors.dueText.copy(alpha = 0.2f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = "Error",
                                tint = mandiColors.dueText,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = mandiColors.dueText
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = loginId,
                    onValueChange = { loginId = it.lowercase().trim() },
                    enabled = !isCreating,
                    singleLine = true,
                    label = { Text("Login ID ya Email") },
                    placeholder = { Text("e.g., tajhotel ya order@hotel.com") },
                    leadingIcon = { Icon(Icons.Rounded.Badge, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_login_id_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        enabled = !isCreating,
                        singleLine = true,
                        label = { Text("Password (6+ chars)") },
                        placeholder = { Text("e.g., mandi1234") },
                        leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                Icon(
                                    imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                    contentDescription = if (passwordVisible) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("create_login_password_input")
                    )
                    OutlinedButton(
                        onClick = { password = generateFriendlyPassword() },
                        enabled = !isCreating,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("generate_password_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = "Generate password",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Button(
                    onClick = { onCreateLogin(loginId, password) },
                    enabled = !isCreating && loginId.isNotBlank() && password.isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("confirm_create_login_button")
                ) {
                    if (isCreating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Login ID ban raha hai…")
                    } else {
                        Text("Create Online Order ID")
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

private fun generateFriendlyPassword(): String {
    val chars = "abcdefghjkmnpqrstuvwxyz23456789"
    val rng = SecureRandom()
    return buildString {
        repeat(8) { append(chars[rng.nextInt(chars.length)]) }
    }
}
