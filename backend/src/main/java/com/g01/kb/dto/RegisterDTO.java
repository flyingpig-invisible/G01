package com.g01.kb.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 注册请求
 */
@Data
public class RegisterDTO {

    @NotBlank(message = "用户名不能为空")
    @Size(min = 4, max = 32, message = "用户名长度需在 4-32 之间")
    private String username;

    @NotBlank(message = "密码不能为空")
    @Size(min = 6, max = 32, message = "密码长度需在 6-32 之间")
    private String password;

    @NotBlank(message = "姓名不能为空")
    private String realName;

    @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确")
    private String phone;

    /**
     * 仅允许注册患者与医护，管理员由系统内置
     */
    @Pattern(regexp = "PATIENT|DOCTOR", message = "角色只能是 PATIENT 或 DOCTOR")
    private String roleCode;

    /**
     * 科室：医生注册必填（患者可为空），用于转人工按科室选择医生
     */
    @Size(max = 32, message = "科室名称不能超过 32 字")
    private String department;
}