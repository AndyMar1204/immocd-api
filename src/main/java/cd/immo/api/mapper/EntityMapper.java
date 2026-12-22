package cd.immo.api.mapper;

import cd.immo.api.dto.*;
import cd.immo.api.entity.Address;
import cd.immo.api.entity.Property;
import cd.immo.api.entity.User;
import cd.immo.api.enums.CurrencyCode;
import cd.immo.api.entity.PropertyPhoto;
import cd.immo.api.storage.StorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;

/** Conversions entités ⇄ DTO (écrites à la main : simples, explicites, sans dépendance supplémentaire). */
@Component
@RequiredArgsConstructor
public class EntityMapper {

    private static final String DEFAULT_COUNTRY = "RDC";

    private final StorageService storage;

    public UserResponse toUserResponse(User u) {
        return new UserResponse(u.getId(), u.getFirstName(), u.getLastName(), u.getEmail(), u.getPhone(),
                u.getRole(), u.getProfilePhotoUrl(), u.isEnabled(), u.isPasswordSet(), u.isProfileCompleted(),
                u.getCreatedAt());
    }

    public PropertyResponse toPropertyResponse(Property p) {
        User o = p.getOwner();
        PropertyResponse.OwnerSummary owner = new PropertyResponse.OwnerSummary(
                o.getId(), o.getFirstName() + " " + o.getLastName(), o.getPhone(), o.getProfilePhotoUrl(), o.getRole());
        return new PropertyResponse(p.getId(), p.getTitle(), p.getDescription(), p.getPropertyType(),
                p.getTransactionType(), p.getPrice(), p.getCurrency(), p.getSurfaceArea(), p.getBedrooms(),
                p.getBathrooms(), toAddressDto(p.getAddress()), owner, p.getStatus(), p.getRejectionReason(),
                p.getCreatedAt(), p.getUpdatedAt(),
                p.getPhotos().stream().map(ph -> storage.url(ph.getStorageKey())).toList(),
                p.getPhotos().stream().map(this::toPhotoResponse).toList(),
                coverThumbnailUrl(p));
    }

    public PhotoResponse toPhotoResponse(PropertyPhoto ph) {
        return new PhotoResponse(ph.getId(), storage.url(ph.getStorageKey()), storage.url(ph.getThumbnailKey()),
                ph.getWidth(), ph.getHeight(), ph.getPosition());
    }

    private String coverThumbnailUrl(Property p) {
        PropertyPhoto cover = p.coverPhoto();
        return cover == null ? null : storage.url(cover.getThumbnailKey());
    }

    public PropertySummary toPropertySummary(Property p) {
        Address a = p.getAddress();
        return new PropertySummary(p.getId(), p.getTitle(), p.getTransactionType(), p.getPrice(), p.getCurrency(),
                a != null ? a.getCity() : null, a != null ? a.getNeighborhood() : null, p.getStatus(), coverThumbnailUrl(p));
    }

    /** @param withContact false : nom et photo seulement (coordonnées masquées) */
    public ContactSummary toContactSummary(User u, boolean withContact) {
        return new ContactSummary(u.getId(), u.getFirstName() + " " + u.getLastName(),
                withContact ? u.getPhone() : null, withContact ? u.getEmail() : null, u.getProfilePhotoUrl());
    }

    public Property toProperty(PropertyRequest r, User owner) {
        Property p = Property.builder()
                .photos(new ArrayList<>())
                .owner(owner).build();
        updateProperty(p, r);
        return p;
    }

    public void updateProperty(Property p, PropertyRequest r) {
        p.setTitle(r.title().trim());
        p.setDescription(r.description().trim());
        p.setPropertyType(r.propertyType());
        p.setTransactionType(r.transactionType());
        p.setPrice(r.price());
        p.setCurrency(r.currency() != null ? r.currency() : CurrencyCode.USD);
        p.setSurfaceArea(r.surfaceArea());
        p.setBedrooms(r.bedrooms());
        p.setBathrooms(r.bathrooms());
        p.setAddress(toAddress(r.address()));
    }

    public Address toAddress(AddressDto d) {
        return Address.builder()
                .country(d.country() == null || d.country().isBlank() ? DEFAULT_COUNTRY : d.country().trim())
                .province(d.province().trim())
                .city(d.city().trim())
                .commune(d.commune())
                .neighborhood(d.neighborhood().trim())
                .street(d.street())
                .streetNumber(d.streetNumber())
                .landmark(d.landmark())
                .latitude(d.latitude())
                .longitude(d.longitude())
                .build();
    }

    public AddressDto toAddressDto(Address a) {
        return new AddressDto(a.getCountry(), a.getProvince(), a.getCity(), a.getCommune(), a.getNeighborhood(),
                a.getStreet(), a.getStreetNumber(), a.getLandmark(), a.getLatitude(), a.getLongitude());
    }
}
