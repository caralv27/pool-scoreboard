package com.example.apptemplate.data.home.mapper

import com.example.apptemplate.data.home.model.HomeSummaryDto
import com.example.apptemplate.domain.home.model.HomeSummary

fun HomeSummaryDto.toDomain() = HomeSummary(name = name, email = email)
