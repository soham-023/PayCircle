package com.paycircle.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateProfileRequest {
    @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters")
    private String name;
    @Pattern(regexp = "^[0-9+]{10,15}$", message = "Phone number must be 10-15 digits")
    private String phone;
    @Pattern(regexp = "^$|^[a-zA-Z0-9.\\-_]{2,256}@[a-zA-Z][a-zA-Z0-9]{1,64}$", message = "UPI ID must look like name@bank")
    private String upiId;
    @Size(max = 255, message = "Avatar URL must be at most 255 characters")
    @Pattern(regexp = "^$|^https?://\\S+$", message = "Avatar URL must start with http:// or https://")
    private String avatarUrl;
}
