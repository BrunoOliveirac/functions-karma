package com.crm.karma.services;

import com.crm.karma.models.Chat;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Component
public class ChatInactivityScheduler {

  private static final Logger log = LoggerFactory.getLogger(ChatInactivityScheduler.class);

  private final ChatService chatService;
  private final TicketService ticketService;
  private final int inactivityCloseDays;

  public ChatInactivityScheduler(
    ChatService chatService,
    TicketService ticketService,
    @Value("${app.chat.inactivity-close-days:5}") int inactivityCloseDays
  ) {
    this.chatService = chatService;
    this.ticketService = ticketService;
    this.inactivityCloseDays = Math.max(inactivityCloseDays, 1);
  }

  @Scheduled(cron = "${app.chat.inactivity-check-cron:0 0 * * * *}")
  public void closeInactiveTicketChats() {
    Instant cutoff = Instant.now().minus(Duration.ofDays(inactivityCloseDays));
    List<Chat> inactiveChats = chatService.findInactiveOpenTicketChats(cutoff);

    for (Chat chat : inactiveChats) {
      if (chat.getTicket() == null) {
        continue;
      }

      try {
        ticketService.finalizeTicketByInactivity(chat.getTicket().getId());
      } catch (Exception e) {
        log.warn("Failed to auto-close inactive ticket chat {}: {}", chat.getId(), e.getMessage());
      }
    }
  }
}

