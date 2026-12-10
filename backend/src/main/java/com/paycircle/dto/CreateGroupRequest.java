package com.paycircle.dto;

import jakarta.validation.constraints.Pattern;

import com.paycircle.enums.GroupCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateGroupRequest {

    @NotBlank(message = "Group name is required")
    @Size(min = 2, max = 100, message = "Group name must be between 2 and 100 characters")
    private String name;

    @Size(max = 255, message = "Description must be at most 255 characters")
    private String description;

    @NotNull(message = "Category is required")
    private GroupCategory category;

    @Size(max = 50, message = "At most 50 members can be invited at once")
    private List<@Pattern(regexp = "^[0-9+]{10,15}$", message = "Phone number must be 10-15 digits") String> initialMemberPhones;
}
