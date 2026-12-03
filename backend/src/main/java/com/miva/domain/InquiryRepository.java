package com.miva.domain;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface InquiryRepository extends JpaRepository<InquiryEntity, Long> {

    List<InquiryEntity> findByStatusOrderByCreatedAtDesc(InquiryStatus status);
}
