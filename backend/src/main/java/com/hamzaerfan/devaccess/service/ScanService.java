
package com.hamzaerfan.devaccess.service;

import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import com.hamzaerfan.devaccess.client.AnalysisClient;
import com.hamzaerfan.devaccess.dto.AnalysisResponse;
import com.hamzaerfan.devaccess.dto.ScanHistoryResponse;
import com.hamzaerfan.devaccess.dto.ScanDetailResponse;
import com.hamzaerfan.devaccess.entity.Scan;
import com.hamzaerfan.devaccess.entity.User;
import com.hamzaerfan.devaccess.repository.ScanRepository;
import com.hamzaerfan.devaccess.repository.UserRepository;

@Service
public class ScanService {

    private final AnalysisClient analysisClient;
    private final ScanRepository scanRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public ScanService(
            AnalysisClient analysisClient,
            ScanRepository scanRepository,
            UserRepository userRepository,
            ObjectMapper objectMapper
    ) {
        this.analysisClient = analysisClient;
        this.scanRepository = scanRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    private User getAuthenticatedUser(String email) {
        return userRepository.findByEmail(email)
                .orElseThrow(() -> new NoSuchElementException("User not found"));
    }

    public ScanDetailResponse createScan(String url, String email) {
        User user = getAuthenticatedUser(email);

        AnalysisResponse response = analysisClient.scan(url);

        if (response.getResults() != null && "completed".equals(response.getStatus())) {
            try {
                String resultsJson = objectMapper.writeValueAsString(response);

                Scan scan = new Scan();
                scan.setUrl(url);
                scan.setScannedAt(Instant.now());
                scan.setResultsJson(resultsJson);
                scan.setUser(user);

                Scan savedScan = scanRepository.save(scan);

                return new ScanDetailResponse(
                        savedScan.getId(),
                        savedScan.getUrl(),
                        savedScan.getScannedAt(),
                        response
                );
            } catch (JacksonException exception) {
                throw new IllegalStateException("Failed to store scan results", exception);
            }
        }

        throw new IllegalStateException("Scan did not complete successfully");
    }

    @Transactional(readOnly = true)
    public List<ScanHistoryResponse> getScanHistory(String email) {
        User user = getAuthenticatedUser(email);

        return scanRepository.findAllByUserIdOrderByScannedAtDesc(user.getId())
                .stream()
                .map(scan -> new ScanHistoryResponse(
                        scan.getId(),
                        scan.getUrl(),
                        scan.getScannedAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public ScanDetailResponse getScanById(Long id, String email) {
        User user = getAuthenticatedUser(email);

        Scan scan = scanRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new NoSuchElementException("Scan not found"));

        try {
            AnalysisResponse scanResults = objectMapper.readValue(
                    scan.getResultsJson(),
                    AnalysisResponse.class
            );

            return new ScanDetailResponse(
                    scan.getId(),
                    scan.getUrl(),
                    scan.getScannedAt(),
                    scanResults
            );
        } catch (JacksonException exception) {
            throw new IllegalStateException("Failed to retrieve scan results", exception);
        }
    }
}
