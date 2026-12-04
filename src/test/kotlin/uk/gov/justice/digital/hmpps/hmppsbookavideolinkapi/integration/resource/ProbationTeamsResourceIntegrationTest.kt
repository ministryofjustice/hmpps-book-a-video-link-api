package uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.integration.resource

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.http.MediaType
import org.springframework.test.context.jdbc.Sql
import org.springframework.test.web.reactive.server.WebTestClient
import org.springframework.test.web.reactive.server.expectBody
import org.springframework.test.web.reactive.server.expectBodyList
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.helper.PROBATION_USER
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.helper.hasSize
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.helper.isBool
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.helper.isEqualTo
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.helper.probationUser
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.helper.probationUserDelius
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.integration.IntegrationTestBase
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.model.ProbationTeam
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.model.request.SetProbationTeamPreferencesRequest
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.model.response.MigratedProbationTeamPreferencesResponse
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.model.response.SetProbationTeamPreferencesResponse
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.repository.ProbationTeamRepository
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.repository.UserProbationRepository
import uk.gov.justice.digital.hmpps.hmppsbookavideolinkapi.service.User

@Sql(
  "classpath:integration-test-data/clean-enabled-probation-team-data.sql",
  "classpath:integration-test-data/clean-user-probation-team-data.sql",
)
class ProbationTeamsResourceIntegrationTest : IntegrationTestBase() {

  @Autowired
  private lateinit var probationTeamRepository: ProbationTeamRepository

  @Autowired
  private lateinit var userProbationRepository: UserProbationRepository

  @Sql("classpath:integration-test-data/seed-enabled-probation-team-data.sql")
  @Test
  fun `should return filtered and unfiltered probation teams`() {
    probationTeamRepository.findAll() hasSize 255 // Including enabled, read ony, and not enabled

    val enabledOnlyTeams = webTestClient.getProbationTeams(true)
    enabledOnlyTeams hasSize 249
    enabledOnlyTeams.all { it.enabled } isBool true

    val allTeams = webTestClient.getProbationTeams(false)
    allTeams hasSize 251
    allTeams.count { it.enabled } isEqualTo 249
    allTeams.count { !it.enabled } isEqualTo 2
    allTeams.count { it.courtTeam } isEqualTo 49
    allTeams.none { it.sentenceManagementTeam } isBool false
  }

  @Sql("classpath:integration-test-data/seed-user-probation-team-data.sql")
  @Test
  fun `should return a list of preferred probation teams for a specified user`() {
    stubUser(probationUser("michael.horden@channel4.com"))
    val listOfPreferredTeams = webTestClient.getUserPreferenceTeams(probationUser("michael.horden@channel4.com"))

    // Check that the user-preferences as setup by the SQL above are returned
    assertThat(listOfPreferredTeams).extracting("probationTeamId").containsExactlyInAnyOrder(1L, 2L)
    assertThat(listOfPreferredTeams).extracting("code").containsExactlyInAnyOrder("BLKPPP", "BARSPP")

    // And that it avoids the preferences set for other users
    assertThat(listOfPreferredTeams).extracting("probationTeamId").doesNotContain(3L)
    assertThat(listOfPreferredTeams).extracting("code").doesNotContain("PPOCFD")
  }

  @Test
  fun `should set a list of preferred probation teams for a specified user`() {
    val newTeams = listOf("BLKPPP", "BARSPP", "PPOCFD")
    val request = SetProbationTeamPreferencesRequest(probationTeamCodes = newTeams)

    userProbationRepository.findAll() hasSize 0

    val response = webTestClient.setUserPreferenceTeams(request, PROBATION_USER)

    assertThat(response?.probationTeamsSaved).isEqualTo(3)
    userProbationRepository.findAll() hasSize 3

    val listOfPreferredTeams = webTestClient.getUserPreferenceTeams(PROBATION_USER)
    assertThat(listOfPreferredTeams).extracting("code").containsAll(newTeams)

    userProbationRepository.deleteAll()
  }

  @Test
  fun `should replace the preferred teams for a specified user`() {
    val teams1 = listOf("BLKPPP", "BARSPP", "PPOCFD")
    val request1 = SetProbationTeamPreferencesRequest(probationTeamCodes = teams1)

    val response = webTestClient.setUserPreferenceTeams(request1, PROBATION_USER)
    assertThat(response?.probationTeamsSaved).isEqualTo(3)

    userProbationRepository.findAll() hasSize 3

    val listOfPreferredTeams = webTestClient.getUserPreferenceTeams(PROBATION_USER)
    assertThat(listOfPreferredTeams).extracting("code").containsAll(teams1)

    // Replace originals with this set of different teams
    val teams2 = listOf("PRESPC", "PRESPM", "BURNPC")
    val request2 = SetProbationTeamPreferencesRequest(probationTeamCodes = teams2)

    webTestClient.setUserPreferenceTeams(request2, PROBATION_USER)

    val newPreferredTeams = webTestClient.getUserPreferenceTeams(PROBATION_USER)
    assertThat(newPreferredTeams).extracting("code").containsAll(teams2)

    userProbationRepository.findAll() hasSize 3
    userProbationRepository.deleteAll()
  }

  @Test
  fun `should migrate team preferences for an nDelius user from their equivalent external account`() {
    // Define the users to migrate preferences from and to.
    // NOTE: External account usernames (usually an email address) are held in UPPERCASE in the tables.
    val externalUser = probationUser(username = "DELIUS.USER@PROBATION.COM", name = "External user")
    val deliusUser = probationUserDelius(username = "X1111", name = "Delius User", email = "delius.user@probation.com")

    // Provide stubbed responses
    stubUser(externalUser)
    stubUser(deliusUser)

    // Set some team preferences for an external account
    val teamsToSet = listOf("BLKPPP", "BARSPP", "PPOCFD")
    val request = SetProbationTeamPreferencesRequest(probationTeamCodes = teamsToSet)
    val response = webTestClient.setUserPreferenceTeams(request, externalUser)

    // Check these preferences are saved
    assertThat(response?.probationTeamsSaved).isEqualTo(3)
    userProbationRepository.findAll() hasSize 3

    // Now migrate these to the matching Delius account
    val migrationResponse = webTestClient.migrateUserPreferencesForDeliusUser(deliusUser)
    assertThat(migrationResponse?.probationTeamsMigrated).isEqualTo(3)

    // Now check these same teams are present against both accounts
    val teamsForDeliusUser = webTestClient.getUserPreferenceTeams(deliusUser)
    assertThat(teamsForDeliusUser).extracting("code").containsAll(teamsToSet)

    // Validate total count of team preferences
    userProbationRepository.findAll() hasSize 6

    // Remove them
    userProbationRepository.deleteAll()
  }

  private fun WebTestClient.getProbationTeams(enabledOnly: Boolean, user: User = PROBATION_USER) = get()
    .uri("/probation-teams?enabledOnly=$enabledOnly")
    .accept(MediaType.APPLICATION_JSON)
    .headers(setAuthorisation(user = user.username, roles = listOf("ROLE_BOOK_A_VIDEO_LINK_ADMIN")))
    .exchange()
    .expectStatus().isOk
    .expectHeader().contentType(MediaType.APPLICATION_JSON)
    .expectBodyList<ProbationTeam>()
    .returnResult().responseBody!!

  private fun WebTestClient.getUserPreferenceTeams(user: User) = get()
    .uri("/probation-teams/user-preferences")
    .accept(MediaType.APPLICATION_JSON)
    .headers(setAuthorisation(user = user.username, roles = listOf("ROLE_BOOK_A_VIDEO_LINK_ADMIN")))
    .exchange()
    .expectStatus().isOk
    .expectHeader().contentType(MediaType.APPLICATION_JSON)
    .expectBodyList<ProbationTeam>()
    .returnResult().responseBody

  private fun WebTestClient.setUserPreferenceTeams(request: SetProbationTeamPreferencesRequest, user: User) = post()
    .uri("/probation-teams/user-preferences/set")
    .bodyValue(request)
    .accept(MediaType.APPLICATION_JSON)
    .headers(setAuthorisation(user = user.username, roles = listOf("ROLE_BOOK_A_VIDEO_LINK_ADMIN")))
    .exchange()
    .expectStatus().isOk
    .expectHeader().contentType(MediaType.APPLICATION_JSON)
    .expectBody<SetProbationTeamPreferencesResponse>()
    .returnResult().responseBody

  private fun WebTestClient.migrateUserPreferencesForDeliusUser(user: User) = put()
    .uri("/probation-teams/user-preferences/delius-migrate")
    .accept(MediaType.APPLICATION_JSON)
    .headers(setAuthorisation(user = user.username, roles = listOf("ROLE_BOOK_A_VIDEO_LINK_ADMIN")))
    .exchange()
    .expectStatus().isOk
    .expectHeader().contentType(MediaType.APPLICATION_JSON)
    .expectBody<MigratedProbationTeamPreferencesResponse>()
    .returnResult().responseBody
}
