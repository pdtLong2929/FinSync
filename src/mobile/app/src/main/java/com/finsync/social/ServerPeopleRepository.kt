package com.finsync.social

import com.finsync.auth.HttpAuthRepository
import com.finsync.groups.objects
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.util.UUID

/** Server groups use their original case-sensitive tokens, never the device draft codes. */
internal class ServerPeopleRepository(
    private val account: HttpAuthRepository,
    private val ownEmail: String,
    private val refreshGroups: suspend () -> Unit
) : PeopleRepository {
    override val connected = true

    override suspend fun load(): PeopleData {
        val rows = account.peopleRequest("GET").checked().getJSONArray("items").objects()
        val friends = mutableListOf<Friendship>()
        val invitations = mutableListOf<GroupInvitation>()
        for (row in rows) {
            val id = row.getString("id")
            val email = row.getString("email")
            val incoming = row.getBoolean("incoming")
            if (row.isNull("groupId")) {
                val person = Person(row.getString("personId"), row.getString("name"), email)
                friends += Friendship(id, person, incoming,
                    if (row.getBoolean("accepted")) ConnectionStatus.Accepted else ConnectionStatus.Pending)
            } else {
                invitations += GroupInvitation(id, row.getString("groupId"), row.getString("groupName"),
                    email, incoming, ConnectionStatus.Pending)
            }
        }
        return PeopleData(friends, invitations)
    }

    override suspend fun execute(command: PeopleCommand): PeopleData {
        suspend fun send(email: String, group: String? = null) = account.peopleRequest("POST",
            body = JSONObject().put("email", requireEmail(email, ownEmail)).put("groupId", group))
        suspend fun reply(id: String, accept: Boolean = false) = account.peopleRequest(
            if (accept) "POST" else "DELETE", UUID.fromString(id))
        val result = when (command) {
            is PeopleCommand.AddFriend -> send(command.email)
            is PeopleCommand.Invite -> send(command.email, command.groupId)
            is PeopleCommand.RemoveFriend -> reply(command.id)
            is PeopleCommand.CancelInvite -> reply(command.id)
            is PeopleCommand.ReplyFriend -> reply(command.id, command.accept)
            is PeopleCommand.ReplyInvite -> reply(command.id, command.accept)
            is PeopleCommand.Join, is PeopleCommand.CancelJoin ->
                throw IllegalArgumentException("Use Join server group with your invitation token.")
        }
        when (result.status) {
            403 -> throw IllegalArgumentException("Only the current group owner can invite members.")
            404 -> throw IllegalArgumentException("This request is no longer available. Refresh the list.")
            409 -> throw IllegalArgumentException("Check the registered email, group membership and pending requests.")
        }
        result.checked()
        return try {
            if (command is PeopleCommand.ReplyInvite && command.accept) refreshGroups()
            load()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            throw IllegalArgumentException("Saved on the server. Refresh to see the latest changes.")
        }
    }
}
