package com.krikbuzz.krikbuzz_api.model;
import jakarta.persistence.*;
@Entity @Table(name="users") public class UserAccount {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 @Column(unique=true,nullable=false) public String email;
 public String displayName; public String passwordHash; public String role="USER";
 public UserAccount(){}
}
