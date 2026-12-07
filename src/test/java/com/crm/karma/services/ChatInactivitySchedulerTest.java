package com.crm.karma.services;

import com.crm.karma.models.Chat;
import com.crm.karma.models.Ticket;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatInactivitySchedulerTest {

  @Mock
  private ChatService chatService;

  @Mock
  private TicketService ticketService;

  @Test
  void closesEachInactiveOpenTicketChat() {
    UUID ticketId = UUID.randomUUID();
    Ticket ticket = Ticket.builder().id(ticketId).build();
    Chat chat = Chat.builder().id(UUID.randomUUID()).ticket(ticket).build();

    when(chatService.findInactiveOpenTicketChats(any(Instant.class))).thenReturn(List.of(chat));

    ChatInactivityScheduler scheduler = new ChatInactivityScheduler(chatService, ticketService, 5);
    scheduler.closeInactiveTicketChats();

    verify(ticketService).finalizeTicketByInactivity(ticketId);
  }
}

