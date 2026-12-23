package com.kiroku.app.data.mapper

import com.kiroku.app.core.model.OfficialSource
import com.kiroku.app.core.network.SeriesGroupsDto

fun SeriesGroupsDto.toOfficialSources(): List<OfficialSource> = groups
    .orEmpty()
    .filter { it.isOfficialPublisher == true && it.active != false }
    .mapNotNull { group ->
        val name = group.name.cleanText()
        val url = group.social?.site.webUrlOrNull()
        if (name == null || url == null) null else OfficialSource(name = name, url = url)
    }.distinctBy { it.url }
    .sortedBy { it.name.lowercase() }
