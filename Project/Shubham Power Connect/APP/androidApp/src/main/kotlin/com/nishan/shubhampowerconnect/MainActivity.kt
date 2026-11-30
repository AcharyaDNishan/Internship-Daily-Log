package com.nishan.shubhampowerconnect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.lifecycleScope
import com.nishan.shubhampowerconnect.data.FirebaseAuthRepositoryImpl
import com.nishan.shubhampowerconnect.data.FirestoreDeliveryRepositoryImpl
import com.nishan.shubhampowerconnect.data.FirestoreInitializer
import com.nishan.shubhampowerconnect.data.FirestoreOrderRepositoryImpl
import com.nishan.shubhampowerconnect.data.FirestoreProductRepositoryImpl
import com.nishan.shubhampowerconnect.data.FirestoreUserRepositoryImpl
import com.nishan.shubhampowerconnect.viewmodel.AuthViewModel
import com.nishan.shubhampowerconnect.viewmodel.OrderViewModel
import com.nishan.shubhampowerconnect.viewmodel.ProductViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val authRepo by lazy { FirebaseAuthRepositoryImpl() }
    private val userRepo by lazy { FirestoreUserRepositoryImpl() }
    private val productRepo by lazy { FirestoreProductRepositoryImpl() }
    private val orderRepo by lazy { FirestoreOrderRepositoryImpl() }
    private val deliveryRepo by lazy { FirestoreDeliveryRepositoryImpl() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        lifecycleScope.launch {
            FirestoreInitializer.initializeFirestoreCollections()
        }

        setContent {
            val authViewModel = remember { AuthViewModel(authRepo, userRepo) }
            val productViewModel = remember { ProductViewModel(productRepo) }
            val orderViewModel = remember { OrderViewModel(orderRepo, deliveryRepo) }

            authViewModel.checkUserSession()

            App(
                authViewModel = authViewModel,
                productViewModel = productViewModel,
                orderViewModel = orderViewModel,
                onSendOtpRequested = { phoneNumber ->
                    lifecycleScope.launch {
                        authRepo.sendOtp(phoneNumber, this@MainActivity).collect { result ->
                            if (result is com.nishan.shubhampowerconnect.data.AuthResult.CodeSent) {
                                authViewModel.onOtpSent(result.verificationId)
                            }
                        }
                    }
                }
            )
        }
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
