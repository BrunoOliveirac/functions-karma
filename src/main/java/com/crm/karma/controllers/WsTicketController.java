package com.crm.karma.controllers;

import com.crm.karma.models.User;
import com.crm.karma.repositories.UserRepository;
import com.crm.karma.services.WsTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/ws")
@PreAuthorize("hasAnyRole('ADMIN', 'MEMBER', 'USER', 'SUPPORT')")
@Tag(name = "WebSocket")
public class WsTicketController {

  public record WsTicketResponse(String ticket) {
  }

  private final WsTicketService wsTicketService;
  private final UserRepository userRepository;

  public WsTicketController(WsTicketService wsTicketService, UserRepository userRepository) {
    this.wsTicketService = wsTicketService;
    this.userRepository = userRepository;
  }

  /**
   * Issue a short-lived single-use ticket for WebSocket authentication
   *
   * @param authentication Represents the token
   * @return Ticket information in string format
   */
  @Operation(summary = "Issue a short-lived single-use ticket for WebSocket authentication")
  @PostMapping("/ticket")
  public WsTicketResponse issueTicket(Authentication authentication) {
    User user = userRepository.findByEmail(authentication.getName())
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User not found"));

    List<String> roles = authentication.getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .toList();

    String ticket = wsTicketService.issue(user.getId(), user.getEmail(), roles);
    return new WsTicketResponse(ticket);
  }
}
