package com.medical.streaming.event;

import com.medical.entity.VitalSignData;

/** Application event raised after a vital record is saved by the business service. */
public record VitalSignPersistedEvent(VitalSignData data, String source) {
}
