package com.riftradar;

import static org.assertj.core.api.Assertions.assertThat;

import com.riftradar.summoner.SummonerDtos.SummonerDashboardResponse;
import com.riftradar.summoner.SummonerSnapshotEntity;
import com.riftradar.summoner.SummonerSnapshotRepository;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureTestRestTemplate
@ActiveProfiles("dev")
class SummonerLookupIT {

    @Autowired
    private TestRestTemplate restTemplate;

    @Autowired
    private SummonerSnapshotRepository snapshotRepository;

    @Test
    void riotIdSharedBySnapshotsFromAnotherGatewayDoesNotBreakLookup() {
        // Simulates switching RIOT_GATEWAY_MODE (or a reused Riot ID): a fresh snapshot with the
        // same Riot ID but a different PUUID already exists in the database.
        snapshotRepository.save(new SummonerSnapshotEntity(
                UUID.randomUUID(), "real-puuid-from-riot", "BR1", "Kami", "BR1",
                300, 1, "CHALLENGER", "I", 1000, 100, 50, 10, Instant.now()));

        ResponseEntity<SummonerDashboardResponse> first = restTemplate.getForEntity(
                "/api/v1/summoners/BR1/Kami/BR1", SummonerDashboardResponse.class);
        ResponseEntity<SummonerDashboardResponse> second = restTemplate.getForEntity(
                "/api/v1/summoners/BR1/Kami/BR1", SummonerDashboardResponse.class);

        assertThat(first.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(second.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(first.getBody().profile().puuid()).startsWith("mock-");
        assertThat(second.getBody().profile().puuid()).isEqualTo(first.getBody().profile().puuid());
        assertThat(second.getBody().cacheHit()).isTrue();
    }
}
