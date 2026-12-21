package com.crm.karma.services;

import com.crm.karma.models.Credential;
import com.crm.karma.repositories.CredentialRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class CredentialService {

  private final CredentialRepository credentialRepository;

  public CredentialService(CredentialRepository credentialRepository) {
    this.credentialRepository = credentialRepository;
  }

  public Credential getByUserId(UUID userId) {
    return credentialRepository.getByUserId(userId).orElse(null);
  }

  @Transactional
  public void add(String hash, UUID userId) {
    Credential credential = new Credential(hash, userId);
    credentialRepository.save(credential);
  }

  @Transactional
  public void updatePassword(UUID userId, String hash) {
    Credential credential = getByUserId(userId);

    if (credential == null) {
      add(hash, userId);
      return;
    }

    credential.setHash(hash);
    credentialRepository.save(credential);
  }

  @Transactional
  public void delete(UUID id) {
    credentialRepository.deleteById(id);
  }
}
