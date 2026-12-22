package com.example

import com.example.core.model.MusicDisplayStyle
import com.example.core.model.PublicProfile
import com.example.core.model.StatusMusicTrack
import com.example.core.model.StatusPrivacy
import com.example.core.model.StatusStory
import com.example.features.status.StatusGifCache
import com.example.features.status.buildAuthorStatusGroupForUser
import com.example.features.status.buildFeedAuthorStatusGroups
import com.example.features.status.canUserViewStatus
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

class StatusGroupAndUpdateTest {

    private val meUid = "user_me"
    private val aliceUid = "user_alice"
    private val bobUid = "user_bob"
    private val charlieUid = "user_charlie"

    private fun story(
        id: String,
        authorUid: String,
        privacy: StatusPrivacy = StatusPrivacy.PUBLIC,
        audienceUids: List<String> = listOf(authorUid),
        createdAtMs: Long = 1_000L
    ): StatusStory = StatusStory(
        id = id,
        authorUid = authorUid,
        authorUsername = "u_$authorUid",
        authorDisplayName = "User $authorUid",
        privacy = privacy.name,
        visibilityPublic = privacy == StatusPrivacy.PUBLIC,
        audienceUids = audienceUids,
        createdAt = Timestamp(Date(createdAtMs))
    )

    @Test
    fun canUserViewStatus_enforcesPublicFollowersSelectedAndPrivateRules() {
        val publicProfile = PublicProfile(uid = aliceUid, privateAccount = false)
        val privateProfile = PublicProfile(uid = aliceUid, privateAccount = true)

        val publicStory = story("s_pub", aliceUid, StatusPrivacy.PUBLIC)
        assertTrue(canUserViewStatus(publicStory, publicProfile, meUid, emptySet()))
        assertFalse(canUserViewStatus(publicStory, privateProfile, meUid, emptySet()))
        assertTrue(canUserViewStatus(publicStory, privateProfile, meUid, setOf(aliceUid)))

        val followersStory = story("s_fol", aliceUid, StatusPrivacy.FOLLOWERS, listOf(aliceUid, bobUid))
        assertFalse(canUserViewStatus(followersStory, publicProfile, meUid, emptySet()))
        assertTrue(canUserViewStatus(followersStory, publicProfile, meUid, setOf(aliceUid)))

        val selectedStory = story("s_sel", aliceUid, StatusPrivacy.CLOSE_FRIENDS, listOf(aliceUid, bobUid))
        assertFalse(canUserViewStatus(selectedStory, publicProfile, meUid, setOf(aliceUid)))
        assertTrue(canUserViewStatus(selectedStory, publicProfile, bobUid, emptySet()))
        assertFalse(canUserViewStatus(selectedStory, privateProfile, bobUid, emptySet()))
        assertTrue(canUserViewStatus(selectedStory, privateProfile, bobUid, setOf(aliceUid)))

        // Blocked users never see stories
        assertFalse(canUserViewStatus(publicStory, publicProfile, meUid, setOf(aliceUid), blockedUids = setOf(aliceUid)))
    }

    @Test
    fun buildFeedAuthorStatusGroups_excludesUnfollowedAndGroupsMultipleStoriesOncePerUser() {
        val profiles = mapOf(
            meUid to PublicProfile(uid = meUid, privateAccount = false),
            aliceUid to PublicProfile(uid = aliceUid, privateAccount = false),
            bobUid to PublicProfile(uid = bobUid, privateAccount = false)
        )
        val stories = listOf(
            story("a_2", aliceUid, createdAtMs = 2000L),
            story("a_1", aliceUid, createdAtMs = 1000L),
            story("b_1", bobUid, createdAtMs = 3000L), // bob is NOT followed -> excluded from feed!
            story("m_1", meUid, createdAtMs = 1500L)
        )

        val groups = buildFeedAuthorStatusGroups(
            stories = stories,
            currentUid = meUid,
            myFollowingUids = setOf(aliceUid),
            profileByUid = profiles,
            blockedUids = emptySet(),
            viewedIds = setOf("a_1")
        )

        assertEquals(2, groups.size)
        assertTrue(groups[0].isOwn)
        assertEquals(aliceUid, groups[1].authorUid)
        assertEquals(listOf("a_1", "a_2"), groups[1].stories.map { it.id })
        assertEquals(1, groups[1].viewedCount)
        assertEquals(1, groups[1].unseenCount)
        assertTrue(groups[1].hasUnseen)
        assertEquals(1, groups[1].firstUnseenIndex)
    }

    @Test
    fun buildAuthorStatusGroupForUser_respectsPrivacyForUnfollowedProfileAndDm() {
        val publicBob = PublicProfile(uid = bobUid, privateAccount = false)
        val privateCharlie = PublicProfile(uid = charlieUid, privateAccount = true)
        val stories = listOf(
            story("b_pub", bobUid, StatusPrivacy.PUBLIC, createdAtMs = 1000L),
            story("b_fol", bobUid, StatusPrivacy.FOLLOWERS, createdAtMs = 2000L),
            story("c_pub", charlieUid, StatusPrivacy.PUBLIC, createdAtMs = 3000L)
        )

        val bobGroup = buildAuthorStatusGroupForUser(
            stories = stories,
            targetUid = bobUid,
            authorProfile = publicBob,
            currentUid = meUid,
            myFollowingUids = emptySet(),
            blockedUids = emptySet(),
            viewedIds = emptySet()
        )
        assertNotNull(bobGroup)
        assertEquals(listOf("b_pub"), bobGroup!!.stories.map { it.id })

        val charlieGroup = buildAuthorStatusGroupForUser(
            stories = stories,
            targetUid = charlieUid,
            authorProfile = privateCharlie,
            currentUid = meUid,
            myFollowingUids = emptySet(),
            blockedUids = emptySet(),
            viewedIds = emptySet()
        )
        assertNull(charlieGroup)
    }

    @Test
    fun compactMusicStyleAndAnimatedGifHelper_workAsExpected() {
        val track = StatusMusicTrack(videoId = "abc", title = "Song")
        assertEquals(MusicDisplayStyle.COMPACT_CHIP.name, track.displayStyle)
        assertTrue(StatusGifCache.isAnimatedGifDataUrl("data:image/gif;base64,R0lGODlhAQAB"))
        assertFalse(StatusGifCache.isAnimatedGifDataUrl("data:image/png;base64,iVBORw0K"))
    }
}
