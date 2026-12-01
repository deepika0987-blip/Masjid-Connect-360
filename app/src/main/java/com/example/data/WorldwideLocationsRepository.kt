package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class GlobalCityLocation(
    val city: String,
    val districtOrCounty: String,
    val stateOrProvince: String,
    val country: String,
    val countryCode: String,
    val postalOrPinCode: String,
    val latitude: Double,
    val longitude: Double,
    val continent: String
) {
    val displayTitle: String
        get() = "$city, $country"

    val displaySubtitle: String
        get() = "$districtOrCounty • $stateOrProvince • Postal/PIN: $postalOrPinCode"
}

object WorldwideLocationsRepository {

    val continents: List<String> = listOf(
        "All",
        "South Asia",
        "Middle East",
        "Europe",
        "North America",
        "Southeast & East Asia",
        "Africa",
        "Oceania",
        "South America"
    )

    val defaultLocation = GlobalCityLocation(
        city = "Pune",
        districtOrCounty = "Pune",
        stateOrProvince = "Maharashtra",
        country = "India",
        countryCode = "IN",
        postalOrPinCode = "411001",
        latitude = 18.5204,
        longitude = 73.8567,
        continent = "South Asia"
    )

    val globalCities: List<GlobalCityLocation> = listOf(
        // South Asia — India
        GlobalCityLocation("Pune", "Pune", "Maharashtra", "India", "IN", "411001", 18.5204, 73.8567, "South Asia"),
        GlobalCityLocation("Pune (Kondhwa)", "Pune", "Maharashtra", "India", "IN", "411048", 18.4689, 73.8902, "South Asia"),
        GlobalCityLocation("Mumbai", "Mumbai City", "Maharashtra", "India", "IN", "400001", 19.0760, 72.8777, "South Asia"),
        GlobalCityLocation("Nagpur", "Nagpur", "Maharashtra", "India", "IN", "440001", 21.1458, 79.0882, "South Asia"),
        GlobalCityLocation("Nashik", "Nashik", "Maharashtra", "India", "IN", "422001", 19.9975, 73.7898, "South Asia"),
        GlobalCityLocation("Chhatrapati Sambhajinagar", "Aurangabad", "Maharashtra", "India", "IN", "431001", 19.8762, 75.3433, "South Asia"),
        GlobalCityLocation("New Delhi", "Central Delhi", "Delhi", "India", "IN", "110001", 28.6139, 77.2090, "South Asia"),
        GlobalCityLocation("New Delhi (Okhla)", "South East Delhi", "Delhi", "India", "IN", "110025", 28.5672, 77.2791, "South Asia"),
        GlobalCityLocation("Bengaluru", "Bengaluru Urban", "Karnataka", "India", "IN", "560001", 12.9716, 77.5946, "South Asia"),
        GlobalCityLocation("Bengaluru (Frazer Town)", "Bengaluru Urban", "Karnataka", "India", "IN", "560005", 12.9968, 77.6132, "South Asia"),
        GlobalCityLocation("Hyderabad", "Hyderabad", "Telangana", "India", "IN", "500001", 17.3850, 78.4867, "South Asia"),
        GlobalCityLocation("Lucknow", "Lucknow", "Uttar Pradesh", "India", "IN", "226001", 26.8467, 80.9462, "South Asia"),
        GlobalCityLocation("Lucknow (Gomti Nagar)", "Lucknow", "Uttar Pradesh", "India", "IN", "226028", 26.8721, 81.0235, "South Asia"),
        GlobalCityLocation("Aligarh", "Aligarh", "Uttar Pradesh", "India", "IN", "202001", 27.8974, 78.0880, "South Asia"),
        GlobalCityLocation("Deoband", "Saharanpur", "Uttar Pradesh", "India", "IN", "247554", 29.6956, 77.6778, "South Asia"),
        GlobalCityLocation("Chennai", "Chennai", "Tamil Nadu", "India", "IN", "600001", 13.0827, 80.2707, "South Asia"),
        GlobalCityLocation("Kolkata", "Kolkata", "West Bengal", "India", "IN", "700001", 22.5726, 88.3639, "South Asia"),
        GlobalCityLocation("Ahmedabad", "Ahmedabad", "Gujarat", "India", "IN", "380001", 23.0225, 72.5714, "South Asia"),
        GlobalCityLocation("Surat", "Surat", "Gujarat", "India", "IN", "395003", 21.1702, 72.8311, "South Asia"),
        GlobalCityLocation("Jaipur", "Jaipur", "Rajasthan", "India", "IN", "302001", 26.9124, 75.7873, "South Asia"),
        GlobalCityLocation("Ajmer", "Ajmer", "Rajasthan", "India", "IN", "305001", 26.4499, 74.6399, "South Asia"),
        GlobalCityLocation("Bhopal", "Bhopal", "Madhya Pradesh", "India", "IN", "462001", 23.2599, 77.4126, "South Asia"),
        GlobalCityLocation("Patna", "Patna", "Bihar", "India", "IN", "800001", 25.5941, 85.1376, "South Asia"),
        GlobalCityLocation("Srinagar", "Srinagar", "Jammu & Kashmir", "India", "IN", "190001", 34.0837, 74.7973, "South Asia"),
        GlobalCityLocation("Kochi", "Ernakulam", "Kerala", "India", "IN", "682001", 9.9312, 76.2673, "South Asia"),
        GlobalCityLocation("Kozhikode", "Kozhikode", "Kerala", "India", "IN", "673001", 11.2588, 75.7804, "South Asia"),
        // South Asia — Pakistan, Bangladesh, Sri Lanka, Nepal, Maldives
        GlobalCityLocation("Karachi", "Karachi South", "Sindh", "Pakistan", "PK", "74200", 24.8607, 67.0011, "South Asia"),
        GlobalCityLocation("Lahore", "Lahore", "Punjab", "Pakistan", "PK", "54000", 31.5204, 74.3587, "South Asia"),
        GlobalCityLocation("Islamabad", "Islamabad Capital Territory", "ICT", "Pakistan", "PK", "44000", 33.6844, 73.0479, "South Asia"),
        GlobalCityLocation("Peshawar", "Peshawar", "Khyber Pakhtunkhwa", "Pakistan", "PK", "25000", 34.0151, 71.5249, "South Asia"),
        GlobalCityLocation("Dhaka", "Dhaka", "Dhaka Division", "Bangladesh", "BD", "1000", 23.8103, 90.4125, "South Asia"),
        GlobalCityLocation("Chattogram", "Chattogram", "Chattogram Division", "Bangladesh", "BD", "4000", 22.3569, 91.7832, "South Asia"),
        GlobalCityLocation("Sylhet", "Sylhet", "Sylhet Division", "Bangladesh", "BD", "3100", 24.8949, 91.8687, "South Asia"),
        GlobalCityLocation("Colombo", "Colombo", "Western Province", "Sri Lanka", "LK", "00100", 6.9271, 79.8612, "South Asia"),
        GlobalCityLocation("Kathmandu", "Kathmandu", "Bagmati", "Nepal", "NP", "44600", 27.7172, 85.3240, "South Asia"),
        GlobalCityLocation("Male", "Kaafu Atoll", "Male City", "Maldives", "MV", "20002", 4.1755, 73.5093, "South Asia"),

        // Middle East
        GlobalCityLocation("Makkah", "Makkah Al-Mukarramah", "Makkah Province", "Saudi Arabia", "SA", "24231", 21.4225, 39.8262, "Middle East"),
        GlobalCityLocation("Madinah", "Al-Madinah Al-Munawwarah", "Madinah Province", "Saudi Arabia", "SA", "42311", 24.4672, 39.6111, "Middle East"),
        GlobalCityLocation("Riyadh", "Riyadh", "Riyadh Province", "Saudi Arabia", "SA", "11564", 24.7136, 46.6753, "Middle East"),
        GlobalCityLocation("Jeddah", "Jeddah", "Makkah Province", "Saudi Arabia", "SA", "21589", 21.4858, 39.1925, "Middle East"),
        GlobalCityLocation("Dammam", "Dammam", "Eastern Province", "Saudi Arabia", "SA", "32241", 26.4207, 50.0888, "Middle East"),
        GlobalCityLocation("Dubai", "Dubai", "Dubai Emirate", "United Arab Emirates", "AE", "25314", 25.2048, 55.2708, "Middle East"),
        GlobalCityLocation("Abu Dhabi", "Abu Dhabi", "Abu Dhabi Emirate", "United Arab Emirates", "AE", "51133", 24.4539, 54.3773, "Middle East"),
        GlobalCityLocation("Sharjah", "Sharjah", "Sharjah Emirate", "United Arab Emirates", "AE", "21111", 25.3463, 55.4209, "Middle East"),
        GlobalCityLocation("Doha", "Ad-Dawhah", "Doha Municipality", "Qatar", "QA", "12210", 25.2854, 51.5310, "Middle East"),
        GlobalCityLocation("Kuwait City", "Al Asimah", "Capital Governorate", "Kuwait", "KW", "13001", 29.3759, 47.9774, "Middle East"),
        GlobalCityLocation("Manama", "Capital Governorate", "Manama", "Bahrain", "BH", "317", 26.2285, 50.5860, "Middle East"),
        GlobalCityLocation("Muscat", "Muscat", "Muscat Governorate", "Oman", "OM", "111", 23.5880, 58.3829, "Middle East"),
        GlobalCityLocation("Amman", "Amman", "Amman Governorate", "Jordan", "JO", "11118", 31.9454, 35.9284, "Middle East"),
        GlobalCityLocation("Jerusalem", "Al-Quds", "Jerusalem", "Palestine", "PS", "91000", 31.7683, 35.2137, "Middle East"),
        GlobalCityLocation("Beirut", "Beirut", "Beirut Governorate", "Lebanon", "LB", "1107 2020", 33.8938, 35.5018, "Middle East"),
        GlobalCityLocation("Baghdad", "Baghdad", "Baghdad Governorate", "Iraq", "IQ", "10001", 33.3152, 44.3661, "Middle East"),
        GlobalCityLocation("Istanbul", "Fatih", "Istanbul", "Turkey", "TR", "34122", 41.0082, 28.9784, "Middle East"),
        GlobalCityLocation("Ankara", "Cankaya", "Ankara", "Turkey", "TR", "06050", 39.9334, 32.8597, "Middle East"),
        GlobalCityLocation("Bursa", "Osmangazi", "Bursa", "Turkey", "TR", "16010", 40.1885, 29.0610, "Middle East"),

        // Europe
        GlobalCityLocation("London", "Tower Hamlets", "Greater London", "United Kingdom", "GB", "E1 6AN", 51.5194, -0.0715, "Europe"),
        GlobalCityLocation("Birmingham", "Birmingham", "West Midlands", "United Kingdom", "GB", "B1 1BB", 52.4862, -1.8904, "Europe"),
        GlobalCityLocation("Manchester", "Manchester", "Greater Manchester", "United Kingdom", "GB", "M1 1AE", 53.4808, -2.2426, "Europe"),
        GlobalCityLocation("Bradford", "Bradford", "West Yorkshire", "United Kingdom", "GB", "BD1 1US", 53.7950, -1.7594, "Europe"),
        GlobalCityLocation("Glasgow", "Glasgow City", "Scotland", "United Kingdom", "GB", "G1 1XQ", 55.8642, -4.2518, "Europe"),
        GlobalCityLocation("Dublin", "Dublin", "Leinster", "Ireland", "IE", "D01 F5P2", 53.3498, -6.2603, "Europe"),
        GlobalCityLocation("Paris", "5th Arrondissement", "Ile-de-France", "France", "FR", "75005", 48.8422, 2.3550, "Europe"),
        GlobalCityLocation("Marseille", "Bouches-du-Rhone", "Provence-Alpes-Cote d'Azur", "France", "FR", "13001", 43.2965, 5.3698, "Europe"),
        GlobalCityLocation("Lyon", "Rhone", "Auvergne-Rhone-Alpes", "France", "FR", "69001", 45.7640, 4.8357, "Europe"),
        GlobalCityLocation("Berlin", "Mitte", "Berlin", "Germany", "DE", "10115", 52.5200, 13.4050, "Europe"),
        GlobalCityLocation("Frankfurt", "Frankfurt am Main", "Hesse", "Germany", "DE", "60311", 50.1109, 8.6821, "Europe"),
        GlobalCityLocation("Munich", "Munich", "Bavaria", "Germany", "DE", "80331", 48.1351, 11.5820, "Europe"),
        GlobalCityLocation("Cologne", "Cologne", "North Rhine-Westphalia", "Germany", "DE", "50667", 50.9375, 6.9603, "Europe"),
        GlobalCityLocation("Amsterdam", "Amsterdam", "North Holland", "Netherlands", "NL", "1012 JS", 52.3676, 4.9041, "Europe"),
        GlobalCityLocation("Rotterdam", "Rotterdam", "South Holland", "Netherlands", "NL", "3011 AD", 51.9244, 4.4777, "Europe"),
        GlobalCityLocation("Brussels", "Brussels-Capital", "Brussels", "Belgium", "BE", "1000", 50.8503, 4.3517, "Europe"),
        GlobalCityLocation("Madrid", "Madrid", "Community of Madrid", "Spain", "ES", "28001", 40.4168, -3.7038, "Europe"),
        GlobalCityLocation("Barcelona", "Barcelona", "Catalonia", "Spain", "ES", "08001", 41.3874, 2.1686, "Europe"),
        GlobalCityLocation("Granada", "Granada", "Andalusia", "Spain", "ES", "18010", 37.1773, -3.5986, "Europe"),
        GlobalCityLocation("Rome", "Roma Capitale", "Lazio", "Italy", "IT", "00184", 41.9028, 12.4964, "Europe"),
        GlobalCityLocation("Milan", "Milano", "Lombardy", "Italy", "IT", "20121", 45.4642, 9.1900, "Europe"),
        GlobalCityLocation("Zurich", "Zurich District", "Zurich", "Switzerland", "CH", "8001", 47.3769, 8.5417, "Europe"),
        GlobalCityLocation("Vienna", "Innere Stadt", "Vienna", "Austria", "AT", "1010", 48.2082, 16.3738, "Europe"),
        GlobalCityLocation("Stockholm", "Stockholm", "Stockholm County", "Sweden", "SE", "111 20", 59.3293, 18.0686, "Europe"),
        GlobalCityLocation("Oslo", "Oslo", "Oslo", "Norway", "NO", "0150", 59.9139, 10.7522, "Europe"),
        GlobalCityLocation("Copenhagen", "Copenhagen", "Capital Region", "Denmark", "DK", "1050", 55.6761, 12.5683, "Europe"),
        GlobalCityLocation("Sarajevo", "Stari Grad", "Sarajevo Canton", "Bosnia and Herzegovina", "BA", "71000", 43.8563, 18.4131, "Europe"),
        GlobalCityLocation("Moscow", "Central Okrug", "Moscow", "Russia", "RU", "101000", 55.7558, 37.6173, "Europe"),

        // North America
        GlobalCityLocation("New York", "Manhattan", "New York", "United States", "US", "10001", 40.7128, -74.0060, "North America"),
        GlobalCityLocation("Dearborn", "Wayne County", "Michigan", "United States", "US", "48126", 42.3223, -83.1763, "North America"),
        GlobalCityLocation("Chicago", "Cook County", "Illinois", "United States", "US", "60601", 41.8781, -87.6298, "North America"),
        GlobalCityLocation("Houston", "Harris County", "Texas", "United States", "US", "77002", 29.7604, -95.3698, "North America"),
        GlobalCityLocation("Dallas", "Dallas County", "Texas", "United States", "US", "75201", 32.7767, -96.7970, "North America"),
        GlobalCityLocation("Los Angeles", "Los Angeles County", "California", "United States", "US", "90012", 34.0522, -118.2437, "North America"),
        GlobalCityLocation("San Francisco", "San Francisco County", "California", "United States", "US", "94102", 37.7749, -122.4194, "North America"),
        GlobalCityLocation("Washington DC", "District of Columbia", "DC", "United States", "US", "20001", 38.9072, -77.0369, "North America"),
        GlobalCityLocation("Atlanta", "Fulton County", "Georgia", "United States", "US", "30303", 33.7490, -84.3880, "North America"),
        GlobalCityLocation("Toronto", "Toronto Division", "Ontario", "Canada", "CA", "M5V 2T6", 43.6532, -79.3832, "North America"),
        GlobalCityLocation("Mississauga", "Peel Region", "Ontario", "Canada", "CA", "L5B 3C2", 43.5890, -79.6441, "North America"),
        GlobalCityLocation("Montreal", "Montreal", "Quebec", "Canada", "CA", "H2Y 1C6", 45.5017, -73.5673, "North America"),
        GlobalCityLocation("Vancouver", "Metro Vancouver", "British Columbia", "Canada", "CA", "V6B 1A1", 49.2827, -123.1207, "North America"),
        GlobalCityLocation("Ottawa", "Ottawa", "Ontario", "Canada", "CA", "K1P 1J1", 45.4215, -75.6972, "North America"),
        GlobalCityLocation("Mexico City", "Cuauhtemoc", "CDMX", "Mexico", "MX", "06000", 19.4326, -99.1332, "North America"),

        // Southeast & East Asia
        GlobalCityLocation("Kuala Lumpur", "Kuala Lumpur", "Federal Territory", "Malaysia", "MY", "50450", 3.1390, 101.6869, "Southeast & East Asia"),
        GlobalCityLocation("Putrajaya", "Putrajaya", "Federal Territory", "Malaysia", "MY", "62000", 2.9264, 101.6964, "Southeast & East Asia"),
        GlobalCityLocation("George Town", "Penang", "Penang", "Malaysia", "MY", "10200", 5.4141, 100.3288, "Southeast & East Asia"),
        GlobalCityLocation("Jakarta", "Central Jakarta", "DKI Jakarta", "Indonesia", "ID", "10710", -6.1702, 106.8314, "Southeast & East Asia"),
        GlobalCityLocation("Surabaya", "Surabaya", "East Java", "Indonesia", "ID", "60111", -7.2575, 112.7521, "Southeast & East Asia"),
        GlobalCityLocation("Bandung", "Bandung", "West Java", "Indonesia", "ID", "40111", -6.9175, 107.6191, "Southeast & East Asia"),
        GlobalCityLocation("Banda Aceh", "Banda Aceh", "Aceh", "Indonesia", "ID", "23242", 5.5483, 95.3238, "Southeast & East Asia"),
        GlobalCityLocation("Singapore", "Central Region", "Singapore", "Singapore", "SG", "188778", 1.3521, 103.8198, "Southeast & East Asia"),
        GlobalCityLocation("Bandar Seri Begawan", "Brunei-Muara", "Brunei-Muara", "Brunei", "BN", "BS8611", 4.9031, 114.9398, "Southeast & East Asia"),
        GlobalCityLocation("Bangkok", "Phra Nakhon", "Bangkok", "Thailand", "TH", "10100", 13.7563, 100.5018, "Southeast & East Asia"),
        GlobalCityLocation("Manila", "Metro Manila", "NCR", "Philippines", "PH", "1000", 14.5995, 120.9842, "Southeast & East Asia"),
        GlobalCityLocation("Tokyo", "Chiyoda", "Tokyo", "Japan", "JP", "100-0001", 35.6762, 139.6503, "Southeast & East Asia"),
        GlobalCityLocation("Osaka", "Kita", "Osaka Prefecture", "Japan", "JP", "530-0001", 34.6937, 135.5023, "Southeast & East Asia"),
        GlobalCityLocation("Seoul", "Yongsan-gu", "Seoul", "South Korea", "KR", "04524", 37.5665, 126.9780, "Southeast & East Asia"),
        GlobalCityLocation("Beijing", "Dongcheng", "Beijing", "China", "CN", "100000", 39.9042, 116.4074, "Southeast & East Asia"),
        GlobalCityLocation("Shanghai", "Huangpu", "Shanghai", "China", "CN", "200000", 31.2304, 121.4737, "Southeast & East Asia"),
        GlobalCityLocation("Hong Kong", "Wan Chai", "Hong Kong SAR", "Hong Kong", "HK", "999077", 22.3193, 114.1694, "Southeast & East Asia"),

        // Africa
        GlobalCityLocation("Cairo", "Cairo", "Cairo Governorate", "Egypt", "EG", "11511", 30.0444, 31.2357, "Africa"),
        GlobalCityLocation("Alexandria", "Alexandria", "Alexandria Governorate", "Egypt", "EG", "21500", 31.2001, 29.9187, "Africa"),
        GlobalCityLocation("Casablanca", "Casablanca-Settat", "Casablanca", "Morocco", "MA", "20000", 33.5731, -7.5898, "Africa"),
        GlobalCityLocation("Rabat", "Rabat-Sale-Kenitra", "Rabat", "Morocco", "MA", "10000", 34.0209, -6.8416, "Africa"),
        GlobalCityLocation("Tunis", "Tunis", "Tunis Governorate", "Tunisia", "TN", "1000", 36.8065, 10.1815, "Africa"),
        GlobalCityLocation("Algiers", "Algiers", "Algiers Province", "Algeria", "DZ", "16000", 36.7538, 3.0588, "Africa"),
        GlobalCityLocation("Lagos", "Lagos Island", "Lagos State", "Nigeria", "NG", "100001", 6.5244, 3.3792, "Africa"),
        GlobalCityLocation("Abuja", "AMAC", "Federal Capital Territory", "Nigeria", "NG", "900001", 9.0765, 7.3986, "Africa"),
        GlobalCityLocation("Kano", "Kano Municipal", "Kano State", "Nigeria", "NG", "700211", 12.0022, 8.5920, "Africa"),
        GlobalCityLocation("Nairobi", "Nairobi Central", "Nairobi County", "Kenya", "KE", "00100", -1.2921, 36.8219, "Africa"),
        GlobalCityLocation("Mombasa", "Mombasa Island", "Mombasa County", "Kenya", "KE", "80100", -4.0435, 39.6682, "Africa"),
        GlobalCityLocation("Dar es Salaam", "Ilala", "Dar es Salaam Region", "Tanzania", "TZ", "11101", -6.7924, 39.2083, "Africa"),
        GlobalCityLocation("Johannesburg", "City of Johannesburg", "Gauteng", "South Africa", "ZA", "2001", -26.2041, 28.0473, "Africa"),
        GlobalCityLocation("Cape Town", "City of Cape Town", "Western Cape", "South Africa", "ZA", "8001", -33.9249, 18.4241, "Africa"),
        GlobalCityLocation("Durban", "eThekwini", "KwaZulu-Natal", "South Africa", "ZA", "4001", -29.8587, 31.0218, "Africa"),
        GlobalCityLocation("Dakar", "Dakar", "Dakar Region", "Senegal", "SN", "10200", 14.7167, -17.4677, "Africa"),
        GlobalCityLocation("Accra", "Accra Metropolitan", "Greater Accra", "Ghana", "GH", "GA-183", 5.6037, -0.1870, "Africa"),
        GlobalCityLocation("Addis Ababa", "Addis Ababa", "Addis Ababa", "Ethiopia", "ET", "1000", 9.0320, 38.7469, "Africa"),
        GlobalCityLocation("Khartoum", "Khartoum", "Khartoum State", "Sudan", "SD", "11111", 15.5007, 32.5599, "Africa"),

        // Oceania
        GlobalCityLocation("Sydney", "City of Sydney", "New South Wales", "Australia", "AU", "2000", -33.8688, 151.2093, "Oceania"),
        GlobalCityLocation("Melbourne", "City of Melbourne", "Victoria", "Australia", "AU", "3000", -37.8136, 144.9631, "Oceania"),
        GlobalCityLocation("Brisbane", "Brisbane", "Queensland", "Australia", "AU", "4000", -27.4705, 153.0260, "Oceania"),
        GlobalCityLocation("Perth", "Perth", "Western Australia", "Australia", "AU", "6000", -31.9505, 115.8605, "Oceania"),
        GlobalCityLocation("Auckland", "Auckland", "Auckland Region", "New Zealand", "NZ", "1010", -36.8509, 174.7645, "Oceania"),
        GlobalCityLocation("Wellington", "Wellington", "Wellington Region", "New Zealand", "NZ", "6011", -41.2865, 174.7762, "Oceania"),

        // South America
        GlobalCityLocation("Sao Paulo", "Sao Paulo", "Sao Paulo", "Brazil", "BR", "01000-000", -23.5505, -46.6333, "South America"),
        GlobalCityLocation("Rio de Janeiro", "Rio de Janeiro", "Rio de Janeiro", "Brazil", "BR", "20010-000", -22.9068, -43.1729, "South America"),
        GlobalCityLocation("Buenos Aires", "Comuna 1", "Buenos Aires", "Argentina", "AR", "C1001", -34.6037, -58.3816, "South America"),
        GlobalCityLocation("Bogota", "Bogota D.C.", "Cundinamarca", "Colombia", "CO", "110111", 4.7110, -74.0721, "South America"),
        GlobalCityLocation("Santiago", "Santiago", "Santiago Metropolitan", "Chile", "CL", "8320000", -33.4489, -70.6693, "South America"),
        GlobalCityLocation("Lima", "Lima", "Lima Province", "Peru", "PE", "15001", -12.0464, -77.0428, "South America")
    )

    fun searchOffline(
        query: String,
        continentFilter: String = "All"
    ): List<GlobalCityLocation> {
        val base = if (continentFilter == "All" || continentFilter.isBlank()) {
            globalCities
        } else {
            globalCities.filter { it.continent.equals(continentFilter, ignoreCase = true) }
        }
        val clean = query.trim().lowercase()
        if (clean.isEmpty()) return base
        val compactQuery = clean.replace(" ", "").replace("-", "")

        return base.filter { loc ->
            val compactPin = loc.postalOrPinCode.lowercase().replace(" ", "").replace("-", "")
            loc.city.lowercase().contains(clean) ||
                loc.districtOrCounty.lowercase().contains(clean) ||
                loc.stateOrProvince.lowercase().contains(clean) ||
                loc.country.lowercase().contains(clean) ||
                loc.postalOrPinCode.lowercase().contains(clean) ||
                compactPin.contains(compactQuery)
        }
    }

    /**
     * Resolves city + full regional hierarchy + PIN/postal code + GPS coordinates
     * when fields are left unadjusted or matched directly from a global city or PIN/postal code.
     */
    fun findMatchForAutoFill(
        cityInput: String,
        pinCodeInput: String
    ): GlobalCityLocation? {
        val cleanPin = pinCodeInput.trim().lowercase().replace(" ", "").replace("-", "")
        val cleanCity = cityInput.trim().lowercase()

        if (cleanPin.length >= 3) {
            globalCities.firstOrNull {
                it.postalOrPinCode.lowercase().replace(" ", "").replace("-", "") == cleanPin
            }?.let { return it }
        }
        if (cleanCity.length >= 2) {
            globalCities.firstOrNull {
                it.city.lowercase() == cleanCity ||
                    it.city.substringBefore(" (").lowercase() == cleanCity
            }?.let { return it }
        }
        return null
    }

    /**
     * Live OpenStreetMap Nominatim lookup for any city, town, village, or postal/PIN code worldwide.
     * Falls back silently to emptyList() when offline or rate-limited.
     */
    suspend fun searchWorldwideOnline(query: String): List<GlobalCityLocation> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()
        runCatching {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = URL("https://nominatim.openstreetmap.org/search?format=jsonv2&addressdetails=1&limit=15&q=$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("User-Agent", "MasjidConnect360-Android/1.0")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) return@runCatching emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONArray(body)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                    val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                    val addr = obj.optJSONObject("address")
                    val city = addr?.optString("city")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("town")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("village")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("municipality")?.takeIf { it.isNotBlank() }
                        ?: obj.optString("name").takeIf { it.isNotBlank() }
                        ?: continue
                    val state = addr?.optString("state")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("region")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("province")?.takeIf { it.isNotBlank() }
                        ?: city
                    val district = addr?.optString("county")?.takeIf { it.isNotBlank() }
                        ?: addr?.optString("state_district")?.takeIf { it.isNotBlank() }
                        ?: city
                    val country = addr?.optString("country")?.takeIf { it.isNotBlank() } ?: "International"
                    val countryCode = addr?.optString("country_code")?.uppercase()?.takeIf { it.isNotBlank() } ?: "WW"
                    val postcode = addr?.optString("postcode")?.takeIf { it.isNotBlank() } ?: "00000"
                    add(
                        GlobalCityLocation(
                            city = city,
                            districtOrCounty = district,
                            stateOrProvince = state,
                            country = country,
                            countryCode = countryCode,
                            postalOrPinCode = postcode,
                            latitude = lat,
                            longitude = lon,
                            continent = "Worldwide Online"
                        )
                    )
                }
            }.distinctBy { "${it.city}|${it.country}|${it.postalOrPinCode}" }
        }.getOrElse { emptyList() }
    }
}
