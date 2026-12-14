package com.impostor.data

import com.impostor.domain.CatalogRepository

actual fun bundledCatalogRepository(locale: AppLocale): CatalogRepository {
    return localizedCatalogRepository(locale, marketForAppLocale(locale)) { fileName ->
        object {}.javaClass.getResourceAsStream("/seed/$fileName")?.bufferedReader()?.use { it.readText() }
    }
}
