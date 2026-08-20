package com.example.tourapp.ui.teacher

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.tourapp.domain.model.Trip
import com.example.tourapp.presentation.teacher.TeacherViewModel
import org.koin.androidx.compose.get
import org.koin.androidx.compose.koinViewModel

@Composable
fun DashboardTripCard(
    trip: Trip,
    onMonitoringClick: () -> Unit,
    onDetailsClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = trip.title,
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = trip.description,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onDetailsClick) {
                    Text("View Details")
                }
                Button(onClick = onMonitoringClick) {
                    Text("Monitor Trip")
                }
            }
        }
    }
}

@Composable
fun TeacherDashboardScreen(
    onNavigateToCreateTrip: () -> Unit,
    onNavigateToTripMonitoring: (String) -> Unit,
    onNavigateToTripDetails: (String) -> Unit,
        teacherViewModel: TeacherViewModel = get()
) {
    val trips by teacherViewModel.trips.collectAsState()
    val isLoading by teacherViewModel.isLoading.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = "My Trips",
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        } else if (trips.isEmpty()) {
            Text(
                text = "No trips created yet",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(16.dp)
            )
        } else {
            LazyColumn {
                items(trips) { trip ->
                    DashboardTripCard(
                        trip = trip,
                        onMonitoringClick = { onNavigateToTripMonitoring(trip.id) },
                        onDetailsClick = { onNavigateToTripDetails(trip.id) }
                    )
                }
            }
        }

        Button(
            onClick = onNavigateToCreateTrip,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp)
        ) {
            Text("Create New Trip")
        }
    }
} 