package net.mixednutz.api.bluesky.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.social.bluesky.api.Bluesky;
import org.springframework.social.bluesky.api.FeedReason;
import org.springframework.social.bluesky.api.FeedResponse;
import org.springframework.social.bluesky.api.FeedViewPost;
import org.springframework.social.bluesky.api.Label;
import org.springframework.social.bluesky.api.PostRecord;
import org.springframework.social.bluesky.api.PostView;
import org.springframework.social.bluesky.api.Profile;
import org.springframework.social.connect.Connection;

import net.mixednutz.api.bluesky.model.BlueskyPostElement;
import net.mixednutz.api.core.model.Page;
import net.mixednutz.api.core.model.PageRequest;
import net.mixednutz.api.model.IPageRequest;
import net.mixednutz.api.model.IPageRequest.Direction;
import net.mixednutz.api.model.IUserSmall;

/**
 * Checks the paging decisions against a mocked Bluesky API, in the order
 * app-server's FeedPoller uses them.
 */
public class BlueskyTimelineAdapterTest {

	private static final String DID = "did:plc:me";
	private static final String HANDLE = "me.example.com";

	private Bluesky api;
	private BlueskyTimelineAdapter adapter;

	@SuppressWarnings("unchecked")
	@BeforeEach
	public void setUp() {
		api = mock(Bluesky.class);
		Connection<Bluesky> conn = mock(Connection.class);
		when(conn.getApi()).thenReturn(api);
		when(api.getDid()).thenReturn(DID);
		adapter = new BlueskyTimelineAdapter(conn);
	}

	//------------------------------------------------------------------
	// Home timeline
	//------------------------------------------------------------------

	@Test
	public void firstPollFetchesNewestPageAndKeepsTimeTokenForNextPoll() {
		when(api.getTimeline(100, null, null)).thenReturn(
				response("older-1", "newest-1", post("p3", "2026-12-01T12:00:00Z"), post("p2", "2026-12-01T11:00:00Z")));

		// What FeedPoller does when it has no stored key yet
		IPageRequest<String> poll = adapter.getTimelinePollRequest((String)null);
		assertEquals(Direction.GREATER_THAN, poll.getDirection());
		assertEquals(100, poll.getPageSize());
		Page<BlueskyPostElement, String> page = adapter.getTimelineStringToken(poll);

		assertEquals(2, page.getItems().size());
		assertEquals("t:2026-12-01T12:00:00Z", page.getNextPage().getStart());
		assertEquals(Direction.GREATER_THAN, page.getNextPage().getDirection());
		assertEquals("older-1", page.getReversePage().getStart());
		assertEquals(Direction.LESS_THAN, page.getReversePage().getDirection());
	}

	@Test
	public void nonTimeNewerTokenIsPassedAsSince() {
		when(api.getTimeline(100, null, "newest-1")).thenReturn(
				response("newest-1", "newest-2", post("p4", "2026-12-01T13:00:00Z")));

		Page<BlueskyPostElement, String> page = adapter.getTimelineStringToken(
				adapter.getTimelinePollRequest("newest-1"));

		verify(api).getTimeline(100, null, "newest-1");
		assertEquals(1, page.getItems().size());
		assertEquals("t:2026-12-01T13:00:00Z", page.getNextPage().getStart());
	}

	@Test
	public void pollWithNothingNewReturnsEmptyPageWithoutTokens() {
		when(api.getTimeline(100, null, "newest-2")).thenReturn(response("newest-2", null));

		Page<BlueskyPostElement, String> page = adapter.getTimelineStringToken(
				adapter.getTimelinePollRequest("newest-2"));

		assertTrue(page.getItems().isEmpty());
		// FeedPoller keeps its previous token when a page is empty
		assertNull(page.getNextPage());
	}

	@Test
	public void olderPagePassesCursor() {
		when(api.getTimeline(20, "older-1", null)).thenReturn(
				response("older-2", "s", post("p1", "2026-12-01T10:00:00Z")));

		Page<BlueskyPostElement, String> page = adapter.getTimeline(PageRequest.next("older-1", 20, Direction.LESS_THAN));

		verify(api).getTimeline(20, "older-1", null);
		assertEquals("older-2", page.getNextPage().getStart());
		assertEquals(Direction.LESS_THAN, page.getNextPage().getDirection());
	}

	@Test
	public void laterPollKeepsOnlyItemsNewerThanTimeToken() {
		when(api.getTimeline(100, null, null)).thenReturn(
				response("older-1", null, post("p3", "2026-12-01T12:00:00Z"), post("p2", "2026-12-01T11:00:00Z")));

		Page<BlueskyPostElement, String> first = adapter.getTimelineStringToken(adapter.getTimelinePollRequest((String)null));
		String token = first.getNextPage().getStart();
		assertEquals("t:2026-12-01T12:00:00Z", token);

		// Next poll: newest page again, keeping only what's newer than the token
		when(api.getTimeline(100, null, null)).thenReturn(
				response("older-1", null, post("p4", "2026-12-01T13:00:00Z"), post("p3", "2026-12-01T12:00:00Z")));
		Page<BlueskyPostElement, String> second = adapter.getTimelineStringToken(adapter.getTimelinePollRequest(token));

		assertEquals(1, second.getItems().size());
		assertEquals("at://did:plc:author/app.bsky.feed.post/p4", second.getItems().get(0).getUri());
		assertEquals("t:2026-12-01T13:00:00Z", second.getNextPage().getStart());
	}

	@Test
	public void pageSizeIsCappedAtBlueskyMaximum() {
		when(api.getTimeline(eq(100), isNull(), isNull())).thenReturn(response(null, null));
		adapter.getTimeline(PageRequest.first(200, Direction.LESS_THAN, String.class));
		verify(api).getTimeline(100, null, null);

		when(api.getTimeline(eq(50), isNull(), isNull())).thenReturn(response(null, null));
		adapter.getTimeline();
		verify(api).getTimeline(50, null, null);
	}

	@Test
	public void publicTimelineIsNotImplementedLikeTwitter() {
		assertNull(adapter.getPublicTimeline());
	}

	@Test
	public void tokensAreInterchangeableBetweenTimelines() {
		// FeedPoller shares one token per feed between the home and user polls
		when(api.getAuthorFeed(DID, 100, null)).thenReturn(
				response(null, null, post("u1", "2026-12-01T12:30:00Z")));
		String userToken = adapter.getUserTimelineStringToken(adapter.getUserTimelinePollRequest((String)null))
				.getNextPage().getStart();
		
		when(api.getTimeline(100, null, null)).thenReturn(
				response(null, null, post("h2", "2026-12-01T12:45:00Z"), post("h1", "2026-12-01T12:15:00Z")));
		Page<BlueskyPostElement, String> home = adapter.getTimelineStringToken(adapter.getTimelinePollRequest(userToken));
		
		assertEquals(1, home.getItems().size(), "only home items newer than the user token's time");
		assertEquals("t:2026-12-01T12:45:00Z", home.getNextPage().getStart());
	}
	
	//------------------------------------------------------------------
	// User (author) timeline
	//------------------------------------------------------------------

	@Test
	public void userTimelinePollUsesTimeTokensBecauseAuthorFeedHasNoSince() {
		when(api.getAuthorFeed(DID, 100, null)).thenReturn(
				response("older-a", null, post("p2", "2026-12-01T11:00:00Z"), post("p1", "2026-12-01T10:00:00Z")));

		Page<BlueskyPostElement, String> first = adapter.getUserTimelineStringToken(
				adapter.getUserTimelinePollRequest((String)null));
		assertEquals(2, first.getItems().size());
		assertEquals("t:2026-12-01T11:00:00Z", first.getNextPage().getStart());
		assertEquals("older-a", first.getReversePage().getStart());

		// A repost entered the feed later than p2, even though the original post is older
		FeedViewPost repost = post("p0", "2026-11-01T00:00:00Z");
		repost.setReason(repostReason("2026-12-01T12:00:00Z"));
		when(api.getAuthorFeed(DID, 100, null)).thenReturn(
				response("older-a", null, repost, post("p2", "2026-12-01T11:00:00Z"), post("p1", "2026-12-01T10:00:00Z")));

		Page<BlueskyPostElement, String> second = adapter.getUserTimelineStringToken(
				adapter.getUserTimelinePollRequest(first.getNextPage().getStart()));
		assertEquals(1, second.getItems().size());
		assertEquals("at://did:plc:author/app.bsky.feed.post/p0", second.getItems().get(0).getUri());
		assertEquals("t:2026-12-01T12:00:00Z", second.getNextPage().getStart());
	}

	@Test
	public void otherUsersTimelineAndOlderPage() {
		when(api.getAuthorFeed("friend.example.com", 30, "older-x")).thenReturn(
				response("older-y", null, post("p1", "2026-12-01T10:00:00Z")));

		Page<BlueskyPostElement, String> page = adapter.getUserTimeline("friend.example.com",
				PageRequest.next("older-x", 30, Direction.LESS_THAN));

		assertEquals(1, page.getItems().size());
		assertEquals("older-y", page.getNextPage().getStart());
		assertEquals(Direction.LESS_THAN, page.getNextPage().getDirection());
	}

	@Test
	public void getUserReadsOwnProfile() {
		Profile profile = profile(DID, HANDLE, "Me");
		when(api.getProfile(DID)).thenReturn(profile);

		IUserSmall user = adapter.getUser();
		assertEquals("@"+HANDLE, user.getUsername());
		assertFalse(user.isPrivate());

		Label label = new Label();
		label.setVal(Label.NO_UNAUTHENTICATED);
		profile.setLabels(Arrays.asList(label));
		assertTrue(adapter.getUser().isPrivate(),
				"!no-unauthenticated makes the feed private, so app-server stops polling it");
	}

	@Test
	public void unrecognizedNewerTokenFetchesNewestPageUnfiltered() {
		when(api.getAuthorFeed(any(), eq(100), isNull())).thenReturn(
				response(null, null, post("p1", "2026-12-01T10:00:00Z")));
		Page<BlueskyPostElement, String> page = adapter.getUserTimeline(HANDLE,
				PageRequest.next("not-a-time-token", 100, Direction.GREATER_THAN));
		assertEquals(1, page.getItems().size());
	}

	//------------------------------------------------------------------
	// Fixtures
	//------------------------------------------------------------------

	private static FeedResponse response(String cursor, String startCursor, FeedViewPost... items) {
		FeedResponse response = new FeedResponse();
		response.setCursor(cursor);
		response.setStartCursor(startCursor);
		response.setFeed(new ArrayList<>(Arrays.asList(items)));
		return response;
	}

	private static FeedViewPost post(String rkey, String indexedAt) {
		PostRecord record = new PostRecord();
		record.setText("post "+rkey);
		record.setCreatedAt(indexedAt);
		PostView post = new PostView();
		post.setUri("at://did:plc:author/app.bsky.feed.post/"+rkey);
		post.setCid("cid-"+rkey);
		post.setAuthor(profile("did:plc:author", "author.example.com", "Author"));
		post.setRecord(record);
		post.setIndexedAt(indexedAt);
		post.setRepostCount(0);
		post.setLikeCount(0);
		FeedViewPost item = new FeedViewPost();
		item.setPost(post);
		return item;
	}

	private static FeedReason repostReason(String indexedAt) {
		FeedReason reason = new FeedReason();
		reason.setType(FeedReason.REPOST);
		reason.setBy(profile("did:plc:me", HANDLE, "Me"));
		reason.setIndexedAt(indexedAt);
		return reason;
	}

	private static Profile profile(String did, String handle, String displayName) {
		Profile profile = new Profile();
		profile.setDid(did);
		profile.setHandle(handle);
		profile.setDisplayName(displayName);
		profile.setLabels(new ArrayList<>(List.of()));
		return profile;
	}

}
