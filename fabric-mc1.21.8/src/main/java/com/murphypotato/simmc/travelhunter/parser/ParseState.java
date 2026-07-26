package com.murphypotato.simmc.travelhunter.parser;

import com.google.gson.annotations.SerializedName;

public enum ParseState {
    @SerializedName("accepted")
    ACCEPTED,
    @SerializedName("needs-review")
    NEEDS_REVIEW
}
