package com.paycircle.dto;

import com.paycircle.enums.GroupCategory;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateGroupRequest {
    @Size(min = 2, max = 100, message = "Group name must be between 2 and 100 characters")
    private String name;
    @Size(max = 255, message = "Description must be at most 255 characters")
    private String description;
    private GroupCategory category;
}
