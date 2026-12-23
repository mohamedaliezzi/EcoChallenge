package com.ecochallenge.app.repository

import com.ecochallenge.app.R
import org.junit.Assert.assertEquals
import org.junit.Test

class ApiErrorsTest {
    @Test fun wrongCredentialsAreNotAnExpiredSession() {
        assertEquals(R.string.error_invalid_credentials, ApiErrors.resolve(401, "Invalid email or password").first)
        assertEquals(R.string.error_session_expired, ApiErrors.resolve(401, null).first)
    }

    @Test fun teamConflictsAreDistinguished() {
        assertEquals(R.string.error_invitee_in_team, ApiErrors.resolve(409, "This user already belongs to a team").first)
        assertEquals(R.string.team_only_one, ApiErrors.resolve(409, "You already belong to a team").first)
    }

    @Test fun unknownMessagesFallBackToTheStatus() {
        assertEquals(R.string.error_server to ErrorKind.SERVER, ApiErrors.resolve(500, "NullPointerException"))
        assertEquals(R.string.error_rate_limit to ErrorKind.RATE_LIMIT, ApiErrors.resolve(429, null))
        assertEquals(R.string.error_file_size, ApiErrors.resolve(413, null).first)
        assertEquals(R.string.error_validation to ErrorKind.BUSINESS, ApiErrors.resolve(400, "whatever"))
    }
}
