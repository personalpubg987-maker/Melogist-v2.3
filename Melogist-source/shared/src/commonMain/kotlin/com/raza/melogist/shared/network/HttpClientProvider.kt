package com.raza.melogist.shared.network

import io.ktor.client.HttpClient

expect fun createHttpClient(): HttpClient
