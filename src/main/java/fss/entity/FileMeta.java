package com.fss.fss.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

import java.time.Instant;

@Setter
@Getter
@NoArgsConstructor
@ToString
@Entity
@Table(name = "file_metadata")
public class FileMeta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column
    private Long id;
    @Column(nullable = false)
    private String originalFileName;
    @Column(nullable = false, unique = true)
    private String storedFileName;
    @Column(nullable = false)
    private Long fileSize;
    @Column(nullable = false)
    private String mimeType;
    @Column(nullable = false)
    private Instant uploadDate;


}
