package com.safelink.safelink_limpopo.dto;

import com.safelink.safelink_limpopo.entity.ContactRelationship;
import com.safelink.safelink_limpopo.entity.TrustedContact;

/** A trusted contact as sent to the frontend. The secret "remove me" hash is never included. */
public record ContactResponse(Long id, String name, ContactRelationship relationship, String phone, String email) {

    public ContactResponse(TrustedContact c) {
        this(c.getId(), c.getName(), c.getRelationship(), c.getPhone(), c.getEmail());
    }
}
