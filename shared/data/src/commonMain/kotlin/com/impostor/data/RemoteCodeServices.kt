package com.impostor.data

import com.impostor.domain.AnalyticsService

fun platformAnalyticsService(): AnalyticsService = FirebaseAnalyticsService()

fun analyticsService(): AnalyticsService = platformAnalyticsService()
