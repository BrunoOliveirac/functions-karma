package com.crm.karma.services;

import com.crm.karma.enums.TicketStatus;
import com.crm.karma.enums.UserType;
import com.crm.karma.models.Ticket;
import com.crm.karma.models.User;
import com.crm.karma.repositories.TicketRepository;
import com.crm.karma.repositories.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketServiceTest {

  @Mock
  private TicketSseHub ticketSseHub;

  @Mock
  private UserRepository userRepository;

  @Mock
  private TicketRepository ticketRepository;

  @Mock
  private NotificationService notificationService;

  @Mock
  private ChatService chatService;

  private TicketService ticketService;

  @BeforeEach
  void setUp() {
    ticketService = new TicketService(
      ticketSseHub,
      userRepository,
      ticketRepository,
      notificationService,
      chatService
    );
  }

  @Test
  void acceptTicketNotifiesTicketCreator() {
    User owner = buildUser(UserType.USER, "Alice");
    User support = buildUser(UserType.SUPPORT, "Bob Support");
    Ticket ticket = buildTicket(TicketStatus.OPEN, owner, null);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
    when(userRepository.findAllByTypeAndDeletedAtIsNullOrderByNameAsc(UserType.SUPPORT))
      .thenReturn(List.of(support));

    ticketService.acceptTicket(ticket.getId(), support);

    assertEquals(TicketStatus.IN_PROGRESS, ticket.getStatus());
    assertEquals(support, ticket.getSupport());

    verify(notificationService).add(
      "ticket_accepted",
      "ticket",
      support,
      owner,
      ticket.getId(),
      ticket.getTitle()
    );
  }

  @Test
  void acceptTicketRejectsNonOpenTicketWithConflict() {
    User owner = buildUser(UserType.USER, "Alice");
    User assignedSupport = buildUser(UserType.SUPPORT, "Bob Support");
    User otherSupport = buildUser(UserType.SUPPORT, "Carol Support");
    Ticket ticket = buildTicket(TicketStatus.IN_PROGRESS, owner, assignedSupport);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> ticketService.acceptTicket(ticket.getId(), otherSupport)
    );

    assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    verify(ticketRepository, never()).save(any());
  }

  @Test
  void supportResolvingTicketNotifiesTicketCreator() {
    User owner = buildUser(UserType.USER, "Alice");
    User support = buildUser(UserType.SUPPORT, "Bob Support");
    Ticket ticket = buildTicket(TicketStatus.IN_PROGRESS, owner, support);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

    ticketService.finalizeTicket(ticket.getId(), TicketStatus.RESOLVED, support);

    verify(notificationService).add(
      "ticket_resolved",
      "ticket",
      support,
      owner,
      ticket.getId(),
      ticket.getTitle()
    );
  }

  @Test
  void supportCancellingTicketNotifiesTicketCreator() {
    User owner = buildUser(UserType.MEMBER, "Alice");
    User support = buildUser(UserType.SUPPORT, "Bob Support");
    Ticket ticket = buildTicket(TicketStatus.IN_PROGRESS, owner, support);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

    ticketService.finalizeTicket(ticket.getId(), TicketStatus.CANCELLED, support);

    verify(notificationService).add(
      "ticket_cancelled",
      "ticket",
      support,
      owner,
      ticket.getId(),
      ticket.getTitle()
    );
  }

  @Test
  void userResolvingInProgressTicketNotifiesAssignedSupport() {
    User owner = buildUser(UserType.USER, "Alice");
    User support = buildUser(UserType.SUPPORT, "Bob Support");
    Ticket ticket = buildTicket(TicketStatus.IN_PROGRESS, owner, support);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

    ticketService.finalizeTicket(ticket.getId(), TicketStatus.RESOLVED, owner);

    verify(notificationService).add(
      "ticket_resolved_by_user",
      "ticket",
      owner,
      support,
      ticket.getId(),
      ticket.getTitle()
    );
  }

  @Test
  void memberCancellingInProgressTicketNotifiesAssignedSupport() {
    User owner = buildUser(UserType.MEMBER, "Alice");
    User support = buildUser(UserType.SUPPORT, "Bob Support");
    Ticket ticket = buildTicket(TicketStatus.IN_PROGRESS, owner, support);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

    ticketService.finalizeTicket(ticket.getId(), TicketStatus.CANCELLED, owner);

    verify(notificationService).add(
      "ticket_cancelled_by_user",
      "ticket",
      owner,
      support,
      ticket.getId(),
      ticket.getTitle()
    );
  }

  @Test
  void userCancellingOpenTicketDoesNotNotifyAnyone() {
    User owner = buildUser(UserType.USER, "Alice");
    Ticket ticket = buildTicket(TicketStatus.OPEN, owner, null);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
    when(userRepository.findAllByTypeAndDeletedAtIsNullOrderByNameAsc(UserType.SUPPORT))
      .thenReturn(List.of());

    ticketService.finalizeTicket(ticket.getId(), TicketStatus.CANCELLED, owner);

    verify(notificationService, never()).add(any(), any(), any(), any(), any(), any());
  }

  @Test
  void otherUserCannotFinalizeSomeoneElsesTicket() {
    User owner = buildUser(UserType.USER, "Alice");
    User attacker = buildUser(UserType.USER, "Eve");
    User support = buildUser(UserType.SUPPORT, "Bob Support");
    Ticket ticket = buildTicket(TicketStatus.IN_PROGRESS, owner, support);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> ticketService.finalizeTicket(ticket.getId(), TicketStatus.CANCELLED, attacker)
    );

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(ticketRepository, never()).save(any());
  }

  @Test
  void unassignedSupportCannotFinalizeTicket() {
    User owner = buildUser(UserType.USER, "Alice");
    User assignedSupport = buildUser(UserType.SUPPORT, "Bob Support");
    User otherSupport = buildUser(UserType.SUPPORT, "Carol Support");
    Ticket ticket = buildTicket(TicketStatus.IN_PROGRESS, owner, assignedSupport);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> ticketService.finalizeTicket(ticket.getId(), TicketStatus.RESOLVED, otherSupport)
    );

    assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    verify(ticketRepository, never()).save(any());
  }

  @Test
  void cannotResolveOpenTicketDirectly() {
    User owner = buildUser(UserType.USER, "Alice");
    Ticket ticket = buildTicket(TicketStatus.OPEN, owner, null);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> ticketService.finalizeTicket(ticket.getId(), TicketStatus.RESOLVED, owner)
    );

    assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    verify(ticketRepository, never()).save(any());
  }

  @Test
  void cannotTransitionAlreadyResolvedTicket() {
    User owner = buildUser(UserType.USER, "Alice");
    User support = buildUser(UserType.SUPPORT, "Bob Support");
    Ticket ticket = buildTicket(TicketStatus.RESOLVED, owner, support);

    when(ticketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));

    ResponseStatusException exception = assertThrows(
      ResponseStatusException.class,
      () -> ticketService.finalizeTicket(ticket.getId(), TicketStatus.RESOLVED, support)
    );

    assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    verify(notificationService, never()).add(any(), any(), any(), any(), any(), any());
  }

  private User buildUser(UserType type, String name) {
    return User.builder()
      .id(UUID.randomUUID())
      .name(name)
      .email(name.toLowerCase().replace(" ", ".") + "@karma.com")
      .type(type)
      .build();
  }

  private Ticket buildTicket(TicketStatus status, User owner, User support) {
    return Ticket.builder()
      .id(UUID.randomUUID())
      .title("Printer issue")
      .description("Paper jam")
      .status(status)
      .user(owner)
      .support(support)
      .build();
  }
}
