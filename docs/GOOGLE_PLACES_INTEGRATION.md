# Google Places API Integration

## Overview
The TourApp now integrates with Google Places API to display real images and information of nearby landmarks. This provides users with authentic, up-to-date photos and details of places around them.

## Features Implemented

### 1. Google Places Service (`GooglePlacesService.kt`)
- **Place Details API**: Fetches detailed information about specific places
- **Place Photos API**: Retrieves high-quality images of landmarks
- **Nearby Search API**: Finds places within a specified radius of user location
- **Error Handling**: Graceful fallback to mock data if API fails

### 2. Real Image Integration
- **AsyncImage Loading**: Uses Coil library for efficient image loading
- **Photo References**: Converts Google's photo references to actual image URLs
- **Fallback Support**: Shows placeholder when no image is available
- **Attribution Support**: Ready to display required photo attributions

### 3. Enhanced Landmark Cards
- **Real Data**: Displays actual place names, ratings, and review counts
- **Dynamic Images**: Shows real photos from Google's database
- **Location-Based**: Finds landmarks within 2km radius of user location
- **Professional Design**: Matches the requested dark theme design

## API Usage

### Required API Key
Do **not** put Maps/Places keys in source or docs. The Android app reads them from `android/local.properties` (gitignored) and injects them at build time:

```
GOOGLE_MAPS_API_KEY=your_google_maps_api_key_here
GOOGLE_PLACES_API_KEY=your_google_places_api_key_here
```

Copy `android/local.properties.template` to `android/local.properties` and fill in keys from Google Cloud Console. Restrict each key to the Android app package `com.example.tourapp` plus your SHA-1.

### API Endpoints Used
1. **Place Details**: `https://maps.googleapis.com/maps/api/place/details/json`
2. **Place Photos**: `https://maps.googleapis.com/maps/api/place/photo`
3. **Nearby Search**: `https://maps.googleapis.com/maps/api/place/nearbysearch/json`

### Request Flow
1. **Location Detection**: App gets user's current location (simulated for demo)
2. **Nearby Search**: Searches for points of interest within 2km radius
3. **Place Details**: Fetches detailed info for each found place
4. **Photo Retrieval**: Gets photo references and converts to image URLs
5. **Display**: Shows real images and data in landmark cards

## Implementation Details

### Dependencies Added
```kotlin
// Coil for image loading
implementation("io.coil-kt:coil-compose:2.5.0")
```

### Key Components
- **`GooglePlacesService`**: Handles all API communications
- **`PlaceDetails`**: Data class for place information
- **`PlacePhoto`**: Data class for photo references
- **`AsyncImage`**: Displays images from URLs
- **Error Handling**: Fallback to mock data if API fails

### Data Structure
```kotlin
data class Landmark(
    val name: String,           // Real place name
    val category: String,       // Place type (e.g., "restaurant")
    val rating: Float,          // Google rating (0-5)
    val reviewCount: Int,       // Number of reviews
    val distance: Float,        // Distance from user
    val latitude: Double,       // Place coordinates
    val longitude: Double,
    val imageUrl: String        // Google photo URL
)
```

## Usage Examples

### Basic Implementation
```kotlin
val placesService = GooglePlacesService(context)
val places = placesService.searchPlacesNearby(
    latitude = 15.1475,
    longitude = 120.5847,
    radius = 2000
)
```

### Photo URL Generation
```kotlin
val photoUrl = placesService.getPhotoUrl(
    photoReference = "CmRaAAAA...",
    maxWidth = 400
)
```

## Benefits

### For Users
- **Real Images**: See actual photos of landmarks
- **Accurate Information**: Get real ratings and reviews
- **Current Data**: Always up-to-date place information
- **Professional Look**: High-quality images enhance user experience

### For Developers
- **Scalable**: Easy to add more places or features
- **Reliable**: Google's robust API infrastructure
- **Cost-Effective**: Reasonable pricing for most use cases
- **Well-Documented**: Extensive Google documentation

## API Limits and Costs

### Free Tier
- **$200 credit** per month for new users
- **Place Details**: $17 per 1,000 requests
- **Place Photos**: $7 per 1,000 requests
- **Nearby Search**: $32 per 1,000 requests

### Optimization Tips
- **Caching**: Cache results to reduce API calls
- **Radius Control**: Adjust search radius based on needs
- **Batch Requests**: Combine multiple place details requests
- **Error Handling**: Implement proper fallbacks

## Future Enhancements

### Potential Improvements
1. **Caching System**: Store API results locally
2. **Offline Support**: Show cached data when offline
3. **More Place Types**: Add restaurants, hotels, etc.
4. **User Reviews**: Display actual user reviews
5. **Directions**: Add navigation to landmarks
6. **Favorites**: Let users save favorite places

### Advanced Features
1. **Real-time Updates**: Refresh data periodically
2. **Custom Categories**: Filter by specific place types
3. **Distance Sorting**: Sort by actual walking distance
4. **Photo Galleries**: Show multiple photos per place
5. **AR Integration**: Overlay place info in AR view

## Troubleshooting

### Common Issues
1. **API Key Invalid**: Check key configuration
2. **No Results**: Verify location coordinates
3. **Image Loading**: Check network connectivity
4. **Rate Limits**: Implement request throttling

### Debug Tips
- Enable network logging
- Check API response status
- Verify photo references
- Test with known locations

## Conclusion

The Google Places API integration significantly enhances the TourApp by providing:
- **Real landmark images** from Google's extensive database
- **Accurate place information** with ratings and reviews
- **Professional appearance** matching modern app standards
- **Scalable architecture** for future enhancements

This implementation provides a solid foundation for location-based features while maintaining excellent user experience and performance.
