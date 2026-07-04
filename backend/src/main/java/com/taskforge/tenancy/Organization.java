package com.taskforge.tenancy;
import jakarta.persistence.*;import java.time.Instant;import java.util.UUID;
@Entity @Table(name="organizations") public class Organization{@Id private UUID id;@Column(nullable=false)private String name;@Column(name="created_at",nullable=false)private Instant createdAt;protected Organization(){}public static Organization create(String name,Instant now){var o=new Organization();o.id=UUID.randomUUID();o.name=name;o.createdAt=now;return o;}public UUID getId(){return id;}public String getName(){return name;}}
