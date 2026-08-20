package com.example.tourapp.data.network

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLConnection
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudFunctionsClient @Inject constructor(
    private val auth: FirebaseAuth
) {
    
    // Firebase Functions v2 URL format
    private val baseUrl = "https://us-central1-tourapp-69eaf.cloudfunctions.net"
    
    suspend fun logoutFromAllDevices(): Result<Unit> {
        return try {
            println("CloudFunctionsClient: Starting logoutFromAllDevices")
            val currentUser = auth.currentUser
            if (currentUser == null) {
                println("CloudFunctionsClient: No user is currently signed in")
                Result.failure(Exception("No user is currently signed in"))
            } else {
                println("CloudFunctionsClient: Getting ID token for user: ${currentUser.uid}")
                val idToken = currentUser.getIdToken(true).await().token
                if (idToken == null) {
                    println("CloudFunctionsClient: Failed to get authentication token")
                    Result.failure(Exception("Failed to get authentication token"))
                } else {
                    println("CloudFunctionsClient: Calling cloud function with token")
                    val response = callCloudFunction("logoutFromAllDevices", emptyMap(), idToken)
                    if (response.isSuccess) {
                        println("CloudFunctionsClient: Cloud function call successful")
                        println("CloudFunctionsClient: Response: ${response.getOrNull()}")
                        Result.success(Unit)
                    } else {
                        println("CloudFunctionsClient: Cloud function call failed: ${response.exceptionOrNull()?.message}")
                        println("CloudFunctionsClient: Exception details: ${response.exceptionOrNull()}")
                        Result.failure(response.exceptionOrNull() ?: Exception("Unknown error"))
                    }
                }
            }
        } catch (e: Exception) {
            println("CloudFunctionsClient: Exception in logoutFromAllDevices: ${e.message}")
            Result.failure(e)
        }
    }
    
    suspend fun getUserDevices(): Result<List<Map<String, Any>>> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Result.failure(Exception("No user is currently signed in"))
            } else {
                val idToken = currentUser.getIdToken(true).await().token
                if (idToken == null) {
                    Result.failure(Exception("Failed to get authentication token"))
                } else {
                    val response = callCloudFunction("getUserDevices", emptyMap(), idToken)
                    if (response.isSuccess) {
                        val result = response.getOrNull()
                        val devices = result?.get("devices") as? List<Map<String, Any>> ?: emptyList()
                        Result.success(devices)
                    } else {
                        Result.failure(response.exceptionOrNull() ?: Exception("Unknown error"))
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun removeDevice(deviceId: String): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Result.failure(Exception("No user is currently signed in"))
            } else {
                val idToken = currentUser.getIdToken(true).await().token
                if (idToken == null) {
                    Result.failure(Exception("Failed to get authentication token"))
                } else {
                    val data = mapOf("deviceId" to deviceId)
                    val response = callCloudFunction("removeDevice", data, idToken)
                    if (response.isSuccess) {
                        Result.success(Unit)
                    } else {
                        Result.failure(response.exceptionOrNull() ?: Exception("Unknown error"))
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    suspend fun cancelPendingSignup(email: String): Result<Unit> {
        return try {
            val currentUser = auth.currentUser
            if (currentUser == null) {
                Result.failure(Exception("No user is currently signed in"))
            } else {
                val idToken = currentUser.getIdToken(true).await().token
                if (idToken == null) {
                    Result.failure(Exception("Failed to get authentication token"))
                } else {
                    val data = mapOf("email" to email)
                    val response = callCloudFunction("cancelPendingSignup", data, idToken)
                    if (response.isSuccess) {
                        Result.success(Unit)
                    } else {
                        Result.failure(response.exceptionOrNull() ?: Exception("Unknown error"))
                    }
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    
    private suspend fun callCloudFunction(
        functionName: String,
        data: Map<String, Any>,
        idToken: String
    ): Result<Map<String, Any>> {
        return withContext(Dispatchers.IO) {
            try {
            val url = URL("$baseUrl/$functionName")
            println("CloudFunctionsClient: Making HTTP request to: $url")
            
            val connection = url.openConnection() as HttpURLConnection
            connection.apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $idToken")
                setRequestProperty("User-Agent", "TourApp-Android/1.0")
                doOutput = true
                connectTimeout = 30000 // 30 seconds
                readTimeout = 30000 // 30 seconds
                useCaches = false
            }
            
            // Firebase Functions v2 callable format
            val requestBody = JSONObject().apply {
                put("data", JSONObject(data))
            }.toString()
            
            println("CloudFunctionsClient: Request body: $requestBody")
            
            // Write request body
            connection.outputStream.use { outputStream ->
                outputStream.write(requestBody.toByteArray())
                outputStream.flush()
            }
            
            println("CloudFunctionsClient: Request sent, getting response...")
            
            val responseCode = connection.responseCode
            println("CloudFunctionsClient: Response code: $responseCode")
            
            val responseBody = try {
                if (responseCode >= 200 && responseCode < 300) {
                    connection.inputStream.bufferedReader().readText()
                } else {
                    connection.errorStream?.bufferedReader()?.readText() ?: "No error message"
                }
            } catch (e: Exception) {
                println("CloudFunctionsClient: Error reading response body: ${e.message}")
                "Error reading response: ${e.message}"
            }
            
            println("CloudFunctionsClient: Response body: $responseBody")
            
            if (responseCode >= 200 && responseCode < 300) {
                println("CloudFunctionsClient: Parsing successful response: $responseBody")
                try {
                    val jsonResponse = JSONObject(responseBody)
                    
                    // Firebase Functions v2 returns the result directly in the response
                    if (jsonResponse.has("result")) {
                        val result = jsonResponse.optJSONObject("result")
                        if (result != null) {
                            val resultMap = mutableMapOf<String, Any>()
                            result.keys().forEach { key ->
                                resultMap[key] = result.get(key)
                            }
                            Result.success(resultMap)
                        } else {
                            Result.success(emptyMap())
                        }
                    } else {
                        // If no result field, the entire response might be the result
                        val resultMap = mutableMapOf<String, Any>()
                        jsonResponse.keys().forEach { key ->
                            resultMap[key] = jsonResponse.get(key)
                        }
                        Result.success(resultMap)
                    }
                } catch (e: Exception) {
                    println("CloudFunctionsClient: Error parsing JSON response: ${e.message}")
                    Result.failure(Exception("Failed to parse response: ${e.message}"))
                }
            } else {
                println("CloudFunctionsClient: HTTP error: $responseCode - $responseBody")
                Result.failure(Exception("HTTP $responseCode: $responseBody"))
            }
            } catch (e: Exception) {
                println("CloudFunctionsClient: Exception in callCloudFunction: ${e.message}")
                println("CloudFunctionsClient: Exception type: ${e.javaClass.simpleName}")
                e.printStackTrace()
                Result.failure(e)
            }
        }
    }
}
