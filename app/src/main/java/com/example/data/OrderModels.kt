package com.example.data

enum class AppTab(val label: String) {
    HOME("Home"),
    EVENTS("Events"),
    CHAPTERS("Chapters"),
    ORDER("Order"),
}

enum class EventCategory(val label: String) {
    ALL("All"),
    SERVICE("Service"),
    FELLOWSHIP("Fellowship"),
    COUNCIL("Council"),
    CEREMONY("Ceremony"),
}

enum class ChapterRegion(val label: String) {
    ALL("All Regions"),
    NORTH_AMERICA("North America"),
    EUROPE("Europe"),
    ASIA_PACIFIC("Asia-Pacific"),
    AFRICA_ME("Africa & ME"),
    LATIN_AMERICA("Latin America"),
}

data class ChivalricPrinciple(
    val id: String,
    val number: String,
    val title: String,
    val latinMotto: String,
    val statement: String,
    val dailyPractice: String,
)

data class OrderPillar(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
)

data class OrderDispatch(
    val id: String,
    val title: String,
    val dateLabel: String,
    val author: String,
    val category: String,
    val summary: String,
    val paragraphs: List<String>,
)

data class OrderEvent(
    val id: String,
    val title: String,
    val dateMonth: String,
    val dateDay: String,
    val dateYear: String,
    val timeRange: String,
    val location: String,
    val isHybrid: Boolean,
    val category: EventCategory,
    val chapterHost: String,
    val description: String,
    val agenda: List<String>,
    val baseAttendees: Int,
    val isFeatured: Boolean = false,
)

data class OrderChapter(
    val id: String,
    val name: String,
    val cityCountry: String,
    val region: ChapterRegion,
    val foundedYear: Int,
    val memberCount: Int,
    val commander: String,
    val meetingCadence: String,
    val contactEmail: String,
    val motto: String,
    val initiatives: List<String>,
    val description: String,
)

data class CoreVirtue(
    val id: String,
    val romanNumeral: String,
    val title: String,
    val summary: String,
    val pledgeText: String,
)

data class MemberInquiry(
    val fullName: String,
    val email: String,
    val preferredChapterId: String,
    val interestArea: String,
    val submittedDate: String,
)
