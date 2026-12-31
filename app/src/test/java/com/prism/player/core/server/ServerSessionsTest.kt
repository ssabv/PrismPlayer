package com.prism.player.core.server

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.*
import org.junit.Test

class ServerSessionsTest {
    @Test fun stableAcrossRestartAndSeparatedByInstallAccountAndServer() {
        val phone = ClientIdentity("phone", "A\"B\r\n", "0.15.117")
        val id = phone.id("a", " Alice ")
        assertEquals(id, ClientIdentity("phone", "Other", "next").id("a", "alice"))
        assertNotEquals(id, ClientIdentity("tablet", "AB", "0.15.117").id("a", "alice"))
        assertNotEquals(id, phone.id("a", "bob"))
        assertNotEquals(id, phone.id("b", "alice"))
        assertEquals(64, id.length)
        assertEquals("AB", phone.device)
        assertEquals(phone.header("a", "Alice") + ", Token=\"ok\"", phone.header("a", "alice", "ok"))
        assertTrue(phone.header("a", "Alice").contains("DeviceId=\"$id\""))
    }

    @Test fun onlyAnAuthenticatedSameEndpoint401RejectsTheToken() {
        val invalid = mutableListOf<Pair<String, String>>()
        val client = OkHttpClient.Builder()
            .addInterceptor(SessionInterceptor { id, token -> invalid.add(id to token) })
            .addInterceptor { chain ->
                val req = chain.request()
                val final = if (req.url.encodedPath == "/cdn") req.newBuilder().url("https://cdn.invalid/").build() else req
                Response.Builder().request(final).protocol(Protocol.HTTP_1_1)
                    .code(if (req.url.encodedPath == "/forbidden") 403 else 401)
                    .message("test").body("".toResponseBody()).build()
            }.build()
        for (path in listOf("login", "cdn", "forbidden", "items")) {
            val req = Request.Builder().url("https://server.invalid/$path").header("X-Emby-Token", "old")
            if (path != "login") req.tag(SessionInterceptor.Account::class.java, SessionInterceptor.Account("server"))
            client.newCall(req.build()).execute().close()
        }
        assertEquals(listOf("server" to "old"), invalid)
    }
}
