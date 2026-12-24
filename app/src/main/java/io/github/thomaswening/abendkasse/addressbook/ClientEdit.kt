package io.github.thomaswening.abendkasse.addressbook

import io.github.thomaswening.abendkasse.database.KnownClient
import io.github.thomaswening.abendkasse.form.FormProblem
import io.github.thomaswening.abendkasse.form.emailProblem
import io.github.thomaswening.abendkasse.form.lacksHouseNumber
import io.github.thomaswening.abendkasse.form.postalCodeProblem
import io.github.thomaswening.abendkasse.invoice.Client
import io.github.thomaswening.abendkasse.invoice.PostalAddress

/** The fields of a client's editor, in the order they are shown. */
internal enum class ClientField {
    NAME,
    STREET,
    POSTAL_CODE,
    CITY,
    EMAIL,
}

/** A stored [client] while the performer changes it, as [VenueEdit] ([REQ-011](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-011)). */
internal data class ClientEdit(
    val client: KnownClient,
    val name: String = client.client.name,
    val street: String = client.client.address.street,
    val postalCode: String = client.client.address.postalCode,
    val city: String = client.client.address.city,
    val email: String = client.email,
    val isSaveTapped: Boolean = false,
) {
    /** The client as it will be stored. */
    val edited: KnownClient
        get() = KnownClient(
            id = client.id,
            client = Client(name.trim(), PostalAddress(street.trim(), postalCode.trim(), city.trim())),
            email = email.trim(),
        )

    val isChanged: Boolean
        get() = edited != client

    /** Why the client cannot be stored: the checks a new client passes too ([REQ-016](https://github.com/thomaswening/abendkasse/blob/main/docs/requirements.md#req-016)). */
    val problems: Map<ClientField, FormProblem>
        get() = buildMap {
            if (name.isBlank()) put(ClientField.NAME, FormProblem.MISSING)
            if (street.isBlank()) put(ClientField.STREET, FormProblem.MISSING)
            postalCodeProblem(postalCode)?.let { problem -> put(ClientField.POSTAL_CODE, problem) }
            if (city.isBlank()) put(ClientField.CITY, FormProblem.MISSING)
            emailProblem(email)?.let { problem -> put(ClientField.EMAIL, problem) }
        }

    /** Whether the street probably lacks its number: a remark that never blocks saving. */
    val lacksHouseNumber: Boolean
        get() = lacksHouseNumber(street)
}
