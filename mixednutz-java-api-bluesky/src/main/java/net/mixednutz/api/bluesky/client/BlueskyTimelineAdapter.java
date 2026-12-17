package net.mixednutz.api.bluesky.client;

import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.social.bluesky.api.Bluesky;
import org.springframework.social.bluesky.api.FeedResponse;
import org.springframework.social.bluesky.api.FeedViewPost;
import org.springframework.social.connect.Connection;

import net.mixednutz.api.bluesky.model.BlueskyPostElement;
import net.mixednutz.api.bluesky.model.BlueskyUser;
import net.mixednutz.api.client.TimelineClient;
import net.mixednutz.api.client.UserClient;
import net.mixednutz.api.core.model.Page;
import net.mixednutz.api.core.model.PageRequest;
import net.mixednutz.api.model.IPage;
import net.mixednutz.api.model.IPageRequest;
import net.mixednutz.api.model.IPageRequest.Direction;
import net.mixednutz.api.model.ITimelineElement;
import net.mixednutz.api.model.IUserSmall;

/**
 * Bluesky timelines, modeled on the old TwitterTimelineAdapter.
 * <p>
 * Tokens are Strings and mean different things by direction:
 * <ul>
 * <li>{@link Direction#LESS_THAN} (older): a Bluesky {@code cursor}, passed
 * through as {@code cursor} (Twitter's max_id).</li>
 * <li>{@link Direction#GREATER_THAN} (newer): {@value #TIME_TOKEN_PREFIX}
 * followed by an ISO-8601 instant. The newest page is fetched and only items
 * that entered the feed after that instant are kept (Twitter's since_id).</li>
 * </ul>
 * "Newer" tokens are times rather than Bluesky's getTimeline {@code startCursor}
 * so that, like Twitter's tweet IDs, a token from the home timeline also means
 * something to the author feed and vice versa. app-server's FeedPoller keeps a
 * single next-page token per feed for both timelines. The author feed has no
 * {@code since} anyway. A non-time "newer" token for the home timeline is still
 * passed to Bluesky as {@code since}.
 * <p>
 * As with Twitter's since_id, a "newer" request returns at most one page (up to
 * 100 items); anything beyond that between two polls is skipped.
 */
public class BlueskyTimelineAdapter implements TimelineClient<String>, UserClient<String> {

	private static final Logger LOG = LoggerFactory.getLogger(BlueskyTimelineAdapter.class);

	/** Prefix of a client-side "newer than this instant" token. */
	public static final String TIME_TOKEN_PREFIX = "t:";

	/** Bluesky's maximum feed page size. */
	static final int MAX_PAGE_SIZE = 100;
	/** Bluesky's default feed page size. */
	static final int DEFAULT_PAGE_SIZE = 50;

	private final Connection<Bluesky> conn;

	public BlueskyTimelineAdapter(Connection<Bluesky> conn) {
		super();
		this.conn = conn;
	}

	//------------------------------------------------------------------
	// TimelineClient: the account's home timeline
	//------------------------------------------------------------------

	@Override
	public <T> IPageRequest<T> getTimelinePollRequest(T start) {
		// Get posts newer than start. Bluesky allows at most 100 per page.
		return PageRequest.next(start, MAX_PAGE_SIZE, Direction.GREATER_THAN);
	}

	@Override
	public Page<BlueskyPostElement, String> getTimeline() {
		return getTimeline(null);
	}

	@Override
	public Page<BlueskyPostElement, String> getTimelineStringToken(IPageRequest<String> pagination) {
		return getTimeline(pagination);
	}

	@Override
	public Page<BlueskyPostElement, String> getTimeline(IPageRequest<String> pagination) {
		int limit = limit(pagination);
		String start = pagination!=null ? pagination.getStart() : null;
		boolean newer = isNewer(pagination);

		FeedResponse response;
		Instant after = null;
		if (start==null) {
			response = conn.getApi().getTimeline(limit, null, null);
		} else if (!newer) {
			response = conn.getApi().getTimeline(limit, cursorOrNull(start), null);
		} else if (isTimeToken(start)) {
			after = parseTimeToken(start);
			response = conn.getApi().getTimeline(limit, null, null);
		} else {
			response = conn.getApi().getTimeline(limit, null, start);
		}

		List<FeedViewPost> items = filterNewerThan(feed(response), after);
		return toPage(items, timeToken(items), response.getCursor(), pagination);
	}

	@Override
	public IPage<? extends ITimelineElement, String> getPublicTimeline() {
		return getPublicTimeline(null);
	}

	@Override
	public IPage<? extends ITimelineElement, String> getPublicTimelineStringToken(IPageRequest<String> pagination) {
		return getPublicTimeline(pagination);
	}

	@Override
	public IPage<? extends ITimelineElement, String> getPublicTimeline(IPageRequest<String> pagination) {
		// Like Twitter: not implemented. Bluesky has no single public timeline
		// endpoint; feed generators (e.g. "Discover") could serve later.
		return null;
	}

	//------------------------------------------------------------------
	// UserClient: an account's own posts and reposts (author feed)
	//------------------------------------------------------------------

	@Override
	public IUserSmall getUser() {
		return getUser(conn.getApi().getDid());
	}

	@Override
	public IUserSmall getUser(String username) {
		return new BlueskyUser(conn.getApi().getProfile(username));
	}

	@Override
	public <T> IPageRequest<T> getUserTimelinePollRequest(T start) {
		return getTimelinePollRequest(start);
	}

	@Override
	public Page<BlueskyPostElement, String> getUserTimeline() {
		return getUserTimeline(conn.getApi().getDid(), null);
	}

	@Override
	public Page<BlueskyPostElement, String> getUserTimeline(IPageRequest<String> pagination) {
		return getUserTimeline(conn.getApi().getDid(), pagination);
	}

	@Override
	public Page<BlueskyPostElement, String> getUserTimelineStringToken(IPageRequest<String> pagination) {
		return getUserTimeline(pagination);
	}

	@Override
	public Page<BlueskyPostElement, String> getUserTimeline(String username) {
		return getUserTimeline(username, null);
	}

	@Override
	public Page<BlueskyPostElement, String> getUserTimelineStringToken(String username,
			IPageRequest<String> pagination) {
		return getUserTimeline(username, pagination);
	}

	/**
	 * Unlike Twitter, Bluesky lets you read any account's feed, so this works
	 * for other users too.
	 */
	@Override
	public Page<BlueskyPostElement, String> getUserTimeline(String username, IPageRequest<String> pagination) {
		int limit = limit(pagination);
		String start = pagination!=null ? pagination.getStart() : null;

		FeedResponse response;
		Instant after = null;
		if (start==null) {
			response = conn.getApi().getAuthorFeed(username, limit, null);
		} else if (!isNewer(pagination)) {
			response = conn.getApi().getAuthorFeed(username, limit, cursorOrNull(start));
		} else {
			// No "since" for author feeds: take the newest page and keep what's newer
			after = isTimeToken(start) ? parseTimeToken(start) : null;
			if (after==null) {
				LOG.warn("Ignoring unrecognized 'newer than' token for {}: {}", username, start);
			}
			response = conn.getApi().getAuthorFeed(username, limit, null);
		}

		List<FeedViewPost> items = filterNewerThan(feed(response), after);
		return toPage(items, timeToken(items), response.getCursor(), pagination);
	}

	@Override
	public void subscribeToUser(String username) {
		// TODO Not implemented (as with Twitter). It would be an
		// app.bsky.graph.follow record.
	}

	//------------------------------------------------------------------
	// Paging
	//------------------------------------------------------------------

	static int limit(IPageRequest<String> pagination) {
		if (pagination==null || pagination.getPageSize()==null || pagination.getPageSize()<=0) {
			return DEFAULT_PAGE_SIZE;
		}
		return Math.min(pagination.getPageSize(), MAX_PAGE_SIZE);
	}

	static boolean isNewer(IPageRequest<String> pagination) {
		return pagination!=null && Direction.GREATER_THAN.equals(pagination.getDirection());
	}

	static boolean isTimeToken(String token) {
		return token!=null && token.startsWith(TIME_TOKEN_PREFIX);
	}

	static Instant parseTimeToken(String token) {
		ZonedDateTime dateTime = BlueskyPostElement.parseDate(token.substring(TIME_TOKEN_PREFIX.length()));
		return dateTime!=null ? dateTime.toInstant() : null;
	}

	/** An "older than" request can't use a time token; start from the newest page. */
	private static String cursorOrNull(String token) {
		return isTimeToken(token) ? null : token;
	}

	/** A "newer than" token for the newest item (the first, as feeds are newest first). */
	static String timeToken(List<FeedViewPost> items) {
		if (items.isEmpty()) {
			return null;
		}
		ZonedDateTime newest = BlueskyPostElement.parseDate(BlueskyPostElement.sortAt(items.get(0)));
		return newest!=null ? TIME_TOKEN_PREFIX+newest.toInstant() : null;
	}

	private static List<FeedViewPost> feed(FeedResponse response) {
		return response!=null && response.getFeed()!=null ? response.getFeed() : Collections.emptyList();
	}

	/**
	 * Keeps items that entered the feed strictly after {@code after}. Items
	 * without a readable time are kept. Returns all items if after is null.
	 */
	static List<FeedViewPost> filterNewerThan(List<FeedViewPost> items, Instant after) {
		if (after==null) {
			return items;
		}
		List<FeedViewPost> newer = new LinkedList<>();
		for (FeedViewPost item: items) {
			ZonedDateTime sortAt = BlueskyPostElement.parseDate(BlueskyPostElement.sortAt(item));
			if (sortAt==null || sortAt.toInstant().isAfter(after)) {
				newer.add(item);
			}
		}
		return newer;
	}

	/**
	 * Wraps items in a Page like TwitterTimelineAdapter.toPage: for a "newer"
	 * request, the next page continues to newer items and the reverse page to
	 * older ones; otherwise the other way round.
	 */
	Page<BlueskyPostElement, String> toPage(List<FeedViewPost> items, String newestToken,
			String olderCursor, IPageRequest<String> pageRequest) {
		LinkedList<BlueskyPostElement> elements = new LinkedList<>();
		for (FeedViewPost item: items) {
			elements.add(new BlueskyPostElement(item));
		}

		Page<BlueskyPostElement, String> page = new Page<>();
		page.setItems(elements);
		if (pageRequest!=null) {
			page.setPageRequest(PageRequest.next(pageRequest.getStart(), pageRequest.getPageSize(),
					pageRequest.getDirection()));
		}
		if (!elements.isEmpty()) {
			int pageSize = pageRequest!=null && pageRequest.getPageSize()!=null && pageRequest.getPageSize()>0
					? limit(pageRequest) : elements.size();
			PageRequest<String> newer = newestToken!=null
					? PageRequest.next(newestToken, pageSize, Direction.GREATER_THAN) : null;
			PageRequest<String> older = olderCursor!=null
					? PageRequest.next(olderCursor, pageSize, Direction.LESS_THAN) : null;
			if (isNewer(pageRequest)) {
				page.setNextPage(newer);
				page.setReversePage(older);
			} else {
				page.setNextPage(older);
				page.setReversePage(newer);
			}
			page.setHasNext(page.getNextPage()!=null);
			page.setHasReverse(page.getReversePage()!=null);
		}
		return page;
	}

}
