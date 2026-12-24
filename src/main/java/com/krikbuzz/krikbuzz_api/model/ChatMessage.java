package com.krikbuzz.krikbuzz_api.model;
import jakarta.persistence.*;
@Entity public class ChatMessage {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
 public String matchId; public Long userId; public String username; @Column(length=1000) public String message;
 public String moderationStatus="APPROVED"; public long createdAt=System.currentTimeMillis();
 public ChatMessage(){}
}
