package com.safelink.safelink_limpopo.dto;

import java.util.List;

/**
 * The answer to SOS and Share my location: who was emailed, and who could not be.
 * Only names are sent back (the frontend already has the contact details).
 */
public record NotifyResponse(List<String> emailed, List<String> failed, boolean locationShared) { }
