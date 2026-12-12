package cd.immo.api.service;

import cd.immo.api.dto.PageResponse;
import cd.immo.api.dto.PropertyResponse;
import cd.immo.api.entity.Favorite;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.User;
import cd.immo.api.enums.PropertyStatus;
import cd.immo.api.exception.ResourceNotFoundException;
import cd.immo.api.mapper.EntityMapper;
import cd.immo.api.repository.FavoriteRepository;
import cd.immo.api.repository.PropertyRepository;
import cd.immo.api.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Favoris des locataires et acheteurs. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FavoriteService {

    /** Statuts affichés dans la liste des favoris (une annonce repassée en modération disparaît de la liste). */
    private static final Set<PropertyStatus> LISTED = EnumSet.of(
            PropertyStatus.PUBLISHED, PropertyStatus.RESERVED, PropertyStatus.SOLD, PropertyStatus.RENTED);

    private final FavoriteRepository favoriteRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final EntityMapper mapper;

    public PageResponse<PropertyResponse> list(User user, Pageable pageable) {
        return PageResponse.of(favoriteRepository.findByUserIdAndPropertyStatusIn(user.getId(), LISTED, pageable)
                .map(f -> mapper.toPropertyResponse(f.getProperty())));
    }

    /** Identifiants des annonces en favori : permet à l'interface d'afficher les cœurs sans charger la liste. */
    public List<Long> propertyIds(User user) {
        return favoriteRepository.findPropertyIdsByUserId(user.getId());
    }

    /** Ajout idempotent : sans effet si l'annonce est déjà en favori. */
    @Transactional
    public void add(User user, Long propertyId) {
        Property property = propertyRepository.findById(propertyId)
                .filter(PropertyService::isPubliclyVisible)
                .orElseThrow(() -> new ResourceNotFoundException("Annonce", propertyId));
        if (favoriteRepository.existsByUserIdAndPropertyId(user.getId(), propertyId)) {
            return;
        }
        favoriteRepository.save(Favorite.builder()
                .user(userRepository.getReferenceById(user.getId()))
                .property(property)
                .build());
    }

    /** Retrait idempotent. */
    @Transactional
    public void remove(User user, Long propertyId) {
        favoriteRepository.deleteByUserAndProperty(user.getId(), propertyId);
    }
}
