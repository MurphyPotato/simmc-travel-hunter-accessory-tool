package com.murphypotato.simmc.travelhunter.domain;

import com.google.gson.annotations.SerializedName;

public enum LocationState {
    @SerializedName("verified")
    VERIFIED,
    @SerializedName("unverified")
    UNVERIFIED,
    @SerializedName("ambiguous")
    AMBIGUOUS
}
