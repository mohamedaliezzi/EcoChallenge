package com.ecochallenge.dto.request;

import jakarta.validation.constraints.NotNull;

public class InvitationResponseRequest {
    @NotNull
    private Boolean accept;

    public Boolean getAccept() { return accept; }
    public void setAccept(Boolean accept) { this.accept = accept; }
}
