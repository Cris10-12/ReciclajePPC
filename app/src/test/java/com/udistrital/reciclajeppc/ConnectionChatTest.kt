package com.udistrital.reciclajeppc

import com.udistrital.reciclajeppc.core.util.forRole
import com.udistrital.reciclajeppc.data.fake.FakeMessageRepository
import com.udistrital.reciclajeppc.data.fake.FakeRequestRepository
import com.udistrital.reciclajeppc.data.fake.FakeSocialRepository
import com.udistrital.reciclajeppc.domain.model.UserRole
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ConnectionChatTest {
    @Test fun chatFollowsConnectionAndIsVisibleInBothRoles() = runBlocking {
        val social = FakeSocialRepository()
        val messages = FakeMessageRepository(FakeRequestRepository(), social)
        val alice = "alice"
        val bob = "bob"
        social.sendRequest(alice, bob).getOrThrow()
        val link = social.observeConnections(alice).first().single().id
        assertTrue(messages.getOrCreateConnectionChat(link, alice).isFailure)
        social.respond(link, true).getOrThrow()

        val id = messages.getOrCreateConnectionChat(link, alice).getOrThrow()
        assertEquals(id, messages.getOrCreateConnectionChat(link, bob).getOrThrow())
        messages.sendMessage(id, alice, "Hola").getOrThrow()
        val chat = messages.observeConversations(bob).first().single()
        assertEquals(1, chat.unreadFor(bob))
        for (role in UserRole.entries) {
            assertEquals(listOf(chat), listOf(chat).forRole(emptyList(), bob, role))
        }
        messages.markAsRead(id, bob)
        assertEquals(0, messages.observeConversation(id).first()!!.unreadFor(bob))
        assertTrue(messages.sendMessage(id, "tercero", "Hola").isFailure)
        social.removeConnection(link).getOrThrow()
        assertTrue(messages.sendMessage(id, bob, "Hola").isFailure)
        assertEquals("Hola", messages.observeConversation(id).first()!!.lastMessage!!.text)
    }
}
