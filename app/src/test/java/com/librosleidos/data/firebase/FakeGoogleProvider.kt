package com.librosleidos.data.firebase

/** Fake [GoogleCredentialProvider] answering with [outcome] and counting requests. */
class FakeGoogleProvider(var outcome: GoogleTokenResult = GoogleTokenResult.Cancelled) :
    GoogleCredentialProvider {
    var requests = 0

    override suspend fun getIdToken(): GoogleTokenResult {
        requests++
        return outcome
    }
}
