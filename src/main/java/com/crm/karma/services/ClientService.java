package com.crm.karma.services;

import com.crm.karma.models.Client;
import com.crm.karma.models.Sector;
import com.crm.karma.repositories.ClientRepository;
import com.crm.karma.requests.PaginatedQueryRequest;
import com.crm.karma.requests.UpsertClientRequest;
import com.crm.karma.utils.NormalizerImage;
import com.crm.karma.validations.Base64JpegValidator;
import lombok.NonNull;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Business logic for client management scoped strictly to the owning user.
 */
@Service
@Transactional(readOnly = true)
public class ClientService {

  private final SectorService sectorService;
  private final ClientRepository clientRepository;

  public ClientService(
      SectorService sectorService,
      ClientRepository clientRepository) {
    this.sectorService = sectorService;
    this.clientRepository = clientRepository;
  }

  /**
   * List paginated non-deleted clients owned by the given user.
   *
   * @param ownerId  Authenticated user's UUID
   * @param query    Optional search term applied to name, e-mail, and notes
   * @param favorite Optional favorite filter
   * @param pageable Pagination information
   * @return Page of matching clients ordered by name
   */
  public Page<@NonNull Client> getAllPaginated(
      UUID ownerId,
      String query,
      Boolean favorite,
      Pageable pageable) {
    return clientRepository.searchByUserId(
        ownerId,
        PaginatedQueryRequest.normalizeQuery(query),
        favorite,
        pageable);
  }

  /**
   * List all active (non-deleted) clients owned by the given user.
   *
   * @param ownerId Authenticated user's UUID
   * @return List of clients ordered by name
   */
  public List<Client> getAll(UUID ownerId) {
    return clientRepository.findAllByUserIdAndDeletedAtIsNullOrderByNameAsc(ownerId);
  }

  /**
   * Find a single non-deleted client owned by the given user.
   *
   * @param clientId Client UUID
   * @param ownerId  Authenticated user's UUID
   * @return The owned client
   * @throws ResponseStatusException 404 Not Found when the client does not exist
   *                                 or belongs to another user
   */
  public Client getById(UUID clientId, UUID ownerId) {
    return clientRepository.findByIdAndUserIdAndDeletedAtIsNull(clientId, ownerId)
        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Client not found!"));
  }

  /**
   * Find non-deleted clients matching the provided IDs that belong to the given
   * user.
   *
   * @param clientIds Requested client UUIDs
   * @param ownerId   Authenticated user's UUID
   * @return Matching owned clients
   */
  public List<Client> getByIds(List<UUID> clientIds, UUID ownerId) {
    if (clientIds == null || clientIds.isEmpty()) {
      return List.of();
    }

    return clientRepository.findAllByIdInAndUserIdAndDeletedAtIsNull(clientIds, ownerId);
  }

  /**
   * Create or update a client belonging to the authenticated user.
   *
   * @param upsertClient Client payload
   * @param ownerId      Authenticated user's UUID
   * @return Saved client UUID
   * @throws ResponseStatusException 404 Not Found when updating a client or
   *                                 referencing a sector not owned by the user
   */
  @Transactional
  public UUID save(UpsertClientRequest upsertClient, UUID ownerId) {
    Base64JpegValidator.decodeAndValidateJpeg(upsertClient.getAvatar(), false);
    Base64JpegValidator.decodeAndValidateJpeg(upsertClient.getCover(), false);

    Client client = upsertClient.getId() != null
        ? getById(upsertClient.getId(), ownerId)
        : new Client();

    client.setBudget(upsertClient.getBudget());
    client.setEmail(upsertClient.getEmail());
    client.setName(upsertClient.getName());
    client.setNotes(upsertClient.getNotes());
    client.setPhone(upsertClient.getPhone());
    client.setUserId(ownerId);

    if (upsertClient.getAvatar() != null) {
      client.setAvatar(NormalizerImage.normalizeImage(upsertClient.getAvatar()));
    }

    if (upsertClient.getCover() != null) {
      client.setCover(NormalizerImage.normalizeImage(upsertClient.getCover()));
    }

    if (upsertClient.getSectorId() != null) {
      Sector sector = sectorService.getById(upsertClient.getSectorId(), ownerId);
      client.setSector(sector);
    }

    Client newClient = clientRepository.save(client);
    return newClient.getId();
  }

  /**
   * Update the favorite flag of a client owned by the authenticated user.
   *
   * @param clientId Client UUID
   * @param favorite New favorite value
   * @param ownerId  Authenticated user's UUID
   */
  @Transactional
  public void toggleFavorite(UUID clientId, Boolean favorite, UUID ownerId) {
    Client client = getById(clientId, ownerId);
    client.setFavorite(favorite);
    clientRepository.save(client);
  }

  /**
   * Soft-delete a client owned by the authenticated user.
   *
   * @param clientId Client UUID
   * @param ownerId  Authenticated user's UUID
   */
  @Transactional
  public void delete(UUID clientId, UUID ownerId) {
    Client client = getById(clientId, ownerId);
    client.setDeletedAt(Instant.now());
    clientRepository.save(client);
  }

  /**
   * Check whether an e-mail address is available within the authenticated user's
   * clients.
   *
   * @param email   Client e-mail to check
   * @param ownerId Authenticated user's UUID
   * @return {@code true} when no active client for this user has the e-mail
   */
  public Boolean checkEmail(String email, UUID ownerId) {
    var client = clientRepository.findByUserIdAndEmailAndDeletedAtIsNull(ownerId, email);
    return client.isEmpty();
  }
}
