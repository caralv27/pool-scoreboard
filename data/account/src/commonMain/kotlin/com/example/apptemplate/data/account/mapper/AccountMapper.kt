package com.example.apptemplate.data.account.mapper

import com.example.apptemplate.data.account.model.UserDto
import com.example.apptemplate.domain.account.model.User

fun UserDto.toDomain() = User(id, name, email, emailVerified, pendingEmail)
