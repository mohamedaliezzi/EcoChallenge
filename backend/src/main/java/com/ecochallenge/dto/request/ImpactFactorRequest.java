package com.ecochallenge.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public class ImpactFactorRequest {
    @NotNull
    @DecimalMin(value = "0", inclusive = true)
    private BigDecimal value;

    @NotBlank
    @Size(max = 300)
    private String source;

    public BigDecimal getValue() { return value; }
    public void setValue(BigDecimal value) { this.value = value; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
}
