package net.mixednutz.api.bluesky.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.time.ZonedDateTime;
import java.util.Arrays;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;
import org.springframework.social.bluesky.api.FeedResponse;
import org.springframework.social.bluesky.api.FeedViewPost;
import org.springframework.social.bluesky.api.Label;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Parses a getTimeline response shaped like the app.bsky lexicons and checks
 * the mapping to BlueskyPostElement.
 */
public class BlueskyPostElementTest {

	/** Same configuration RestTemplate's Jackson converter uses. */
	private final ObjectMapper mapper = Jackson2ObjectMapperBuilder.json().build();

	private FeedResponse response;

	/** Replies: to a post, a deleted post, a blocked account, no thread, and a reposted reply. */
	private FeedResponse replies;

	@BeforeEach
	public void setUp() throws Exception {
		try (InputStream in = getClass().getResourceAsStream("/getTimeline-response.json")) {
			response = mapper.readValue(in, FeedResponse.class);
		}
		try (InputStream in = getClass().getResourceAsStream("/getTimeline-replies.json")) {
			replies = mapper.readValue(in, FeedResponse.class);
		}
	}

	@Test
	public void parsesFeedResponse() {
		assertEquals("older-cursor-1", response.getCursor());
		assertEquals("newest-cursor-1", response.getStartCursor());
		assertEquals(2, response.getFeed().size());

		FeedViewPost first = response.getFeed().get(0);
		assertNull(first.getReason());
		assertEquals("Hello from Alice", first.getPost().getRecord().getText());
		assertEquals("did:plc:alice111", first.getPost().getAuthor().getDid());

		FeedViewPost second = response.getFeed().get(1);
		assertTrue(second.getReason().isRepost());
		assertEquals("carol.example.com", second.getReason().getBy().getHandle());
	}

	@Test
	public void mapsPost() {
		BlueskyPostElement element = new BlueskyPostElement(response.getFeed().get(0));

		assertEquals("@alice.example.com", element.getPostedByUser().getUsername());
		assertEquals("Alice", element.getPostedByUser().getDisplayName());
		assertEquals("did:plc:alice111", ((BlueskyUser)element.getPostedByUser()).getProviderId());
		assertEquals("https://bsky.app/profile/alice.example.com", ((BlueskyUser)element.getPostedByUser()).getUrl());
		assertEquals("https://cdn.example.com/avatar/alice.jpg", element.getPostedByUser().getAvatar().getSrc());
		assertFalse(element.getPostedByUser().isPrivate());

		// Posted on = the record's createdAt; pagination = indexedAt
		assertEquals(ZonedDateTime.parse("2026-12-01T10:00:00.000Z").toInstant(), element.getPostedOnDate().toInstant());
		assertEquals("2026-12-01T10:00:01.000Z", element.getPaginationId());

		assertEquals("Hello from Alice", element.getDescription());
		assertEquals("at://did:plc:alice111/app.bsky.feed.post/3kaaaaaaaaa2", element.getProviderId());
		assertEquals("at://did:plc:alice111/app.bsky.feed.post/3kaaaaaaaaa2", element.getUri());
		assertEquals("https://bsky.app/profile/alice.example.com/post/3kaaaaaaaaa2", element.getUrl());
		assertEquals("{\"uri\":\"at://did:plc:alice111/app.bsky.feed.post/3kaaaaaaaaa2\",\"cid\":\"bafyreialice2\"}",
				element.getReference());
		assertEquals("https://embed.bsky.app/oembed?url=https%3A%2F%2Fbsky.app%2Fprofile%2Falice.example.com%2Fpost%2F3kaaaaaaaaa2",
				element.getAlternateLinks().iterator().next().getHref());
		assertEquals(2, element.getReshares().get(0).getCount());
		assertEquals(3, element.getLikes().getCount());
		assertFalse(element.isLoginRequired());
		assertNull(element.getOriginalAuthor(), "not a repost");
		assertFalse(element.isReply());
		assertNull(element.getReplyToUser());
		assertNull(element.getReplyToUrl());
	}

	@Test
	public void authorHidingFromLoggedOutViewersGetsNoEmbed() {
		FeedViewPost item = response.getFeed().get(0);
		Label label = new Label();
		label.setVal(Label.NO_UNAUTHENTICATED);
		item.getPost().getAuthor().setLabels(Arrays.asList(label));

		BlueskyPostElement element = new BlueskyPostElement(item);

		assertTrue(element.isLoginRequired());
		assertTrue(element.getAlternateLinks().isEmpty(), "Bluesky refuses to embed it, so no oEmbed link");
		assertEquals("https://bsky.app/profile/alice.example.com/post/3kaaaaaaaaa2", element.getUrl());
	}

	@Test
	public void mapsRepostLikeARetweet() {
		BlueskyPostElement element = new BlueskyPostElement(response.getFeed().get(1));

		// Who reposted it, and when
		assertEquals("@carol.example.com", element.getPostedByUser().getUsername());
		assertTrue(element.getPostedByUser().isPrivate(), "!no-unauthenticated self-label");
		assertEquals(ZonedDateTime.parse("2026-12-01T09:00:00.000Z").toInstant(), element.getPostedOnDate().toInstant());
		assertEquals("2026-12-01T09:00:00.000Z", element.getPaginationId());

		// Everything else from the original post. Bob's handle doesn't verify,
		// so the URL uses his DID.
		assertEquals("Bob's original post", element.getDescription());
		assertEquals("at://did:plc:bob22222/app.bsky.feed.post/3kbbbbbbbbb1", element.getProviderId());
		assertEquals("https://bsky.app/profile/did:plc:bob22222/post/3kbbbbbbbbb1", element.getUrl());
		assertEquals(5, element.getReshares().get(0).getCount());
		assertEquals(8, element.getLikes().getCount());
		// Carol hides from logged-out viewers, but the post is Bob's
		assertFalse(element.isLoginRequired());
		assertFalse(element.getAlternateLinks().isEmpty());
		// The original post's author, so the timeline can show both
		assertEquals("did:plc:bob22222", element.getOriginalAuthor().getProviderId());
		assertEquals("https://bsky.app/profile/did:plc:bob22222", element.getOriginalAuthor().getUrl());
		assertFalse(element.isReply());
	}

	@Test
	public void mapsReply() {
		BlueskyPostElement element = new BlueskyPostElement(replies.getFeed().get(0));

		assertTrue(element.isReply());
		assertEquals("@alice.example.com", element.getReplyToUser().getUsername());
		assertEquals("Alice", element.getReplyToUser().getDisplayName());
		// The parent, not the thread's root
		assertEquals("https://bsky.app/profile/alice.example.com/post/3kaaaaaaaaa2", element.getReplyToUrl());
		assertEquals("@dave.example.com", element.getPostedByUser().getUsername());
		assertNull(element.getOriginalAuthor());
	}

	@Test
	public void replyToDeletedPostHasNoAuthor() {
		BlueskyPostElement element = new BlueskyPostElement(replies.getFeed().get(1));

		assertTrue(element.isReply());
		assertNull(element.getReplyToUser());
		assertNull(element.getReplyToUrl());
	}

	@Test
	public void replyToBlockedAccountHasNoAuthor() {
		BlueskyPostElement element = new BlueskyPostElement(replies.getFeed().get(2));

		assertTrue(element.isReply());
		assertNull(element.getReplyToUser(), "a blocked post's author has only a DID");
		assertNull(element.getReplyToUrl());
	}

	@Test
	public void replyWithoutThreadIsStillAReply() {
		BlueskyPostElement element = new BlueskyPostElement(replies.getFeed().get(3));

		assertTrue(element.isReply(), "from the record's own reply field");
		assertNull(element.getReplyToUser());
		assertNull(element.getReplyToUrl());
	}

	@Test
	public void mapsRepostedReply() {
		BlueskyPostElement element = new BlueskyPostElement(replies.getFeed().get(4));

		assertEquals("@carol.example.com", element.getPostedByUser().getUsername());
		assertEquals("@dave.example.com", element.getOriginalAuthor().getUsername());
		assertTrue(element.isReply());
		assertEquals("@alice.example.com", element.getReplyToUser().getUsername());
	}

	@Test
	public void malformedCreatedAtFallsBackToIndexedAt() {
		// Same post, seen without the repost reason
		FeedViewPost item = response.getFeed().get(1);
		item.setReason(null);
		BlueskyPostElement element = new BlueskyPostElement(item);

		assertEquals(ZonedDateTime.parse("2026-11-30T08:00:00.000Z").toInstant(), element.getPostedOnDate().toInstant());
		// No display name: falls back to the handle
		assertEquals("handle.invalid", element.getPostedByUser().getDisplayName());
	}

	@Test
	public void survivesJsonRoundTrip() throws Exception {
		// app-server stores elements as JSON and reads them back by class name
		BlueskyPostElement element = new BlueskyPostElement(response.getFeed().get(0));
		String json = mapper.writeValueAsString(element);
		BlueskyPostElement copy = mapper.readValue(json, BlueskyPostElement.class);

		assertEquals(element.getUri(), copy.getUri());
		assertEquals(element.getUrl(), copy.getUrl());
		assertEquals(element.getDescription(), copy.getDescription());
		assertEquals(element.getPaginationId(), copy.getPaginationId());
		assertEquals(element.getPostedOnDate().toInstant(), copy.getPostedOnDate().toInstant());
		assertEquals(element.isLoginRequired(), copy.isLoginRequired());
		assertNotNull(copy.getLikes());
		assertEquals(3, copy.getLikes().getCount());
	}

	@Test
	public void repostAndReplySurviveJsonRoundTrip() throws Exception {
		BlueskyPostElement element = new BlueskyPostElement(replies.getFeed().get(4));
		String json = mapper.writeValueAsString(element);
		BlueskyPostElement copy = mapper.readValue(json, BlueskyPostElement.class);

		assertEquals("@dave.example.com", copy.getOriginalAuthor().getUsername());
		assertTrue(copy.isReply());
		assertEquals("@alice.example.com", copy.getReplyToUser().getUsername());
		assertEquals("https://bsky.app/profile/alice.example.com/post/3kaaaaaaaaa2", copy.getReplyToUrl());
	}

}
