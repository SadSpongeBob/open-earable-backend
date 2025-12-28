package com.openearable.api.auth.model.http

import com.fasterxml.jackson.annotation.JsonProperty

class AuthenticationResponse(
    @JsonProperty("accessToken") val accessToken: String,
    @JsonProperty("refreshToken") val refreshToken: String,
)
