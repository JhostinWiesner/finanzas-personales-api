package com.icesi.dto;

import lombok.Data;

@Data
public class RegisterForm {
    private String email;
    private String fullName;
    private String password;
    private String confirmPassword;
    private String academicProgram;
    private String currency = "COP";
}