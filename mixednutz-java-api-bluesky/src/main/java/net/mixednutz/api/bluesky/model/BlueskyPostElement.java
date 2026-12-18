package net.mixednutz.api.bluesky.model;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;

import org.springframework.social.bluesky.api.FeedReason;
import org.springframework.social.bluesky.api.FeedViewPost;
import org.springframework.social.bluesky.api.MessageReference;
import org.springframework.social.bluesky.api.Post;
import org.springframework.social.bluesky.api.PostView;
import org.springframework.social.bluesky.api.RecordResponse;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import net.mixednutz.api.bluesky.BlueskyFeedType;
import net.mixednutz.api.core.model.AlternateLink;
import net.mixednutz.api.core.model.ReshareCount;
import net.mixednutz.api.core.model.TimelineElement;
import net.mixednutz.api.model.ITimelineElement;

@JsonIgnoreProperties(ignoreUnknown=true)
public class BlueskyPostElement extends TimelineElement implements ITimelineElement {

	private static final String APPLICATION_JSON_OEMBED = "application/json+oembed";

	private static TimelineElement.Type TYPE = new TimelineElement.Type(){
		BlueskyFeedType feedType = BlueskyFeedType.getInstance();
		@Override
		public String getName() {return "post";}
		@Override
		public String getNamespace() {return feedType.getHostName();}
		@Override
		public String getId() {return feedType.getId()+"_"+getName();}
		};

	private LikeCount likes;
	
	/**
	 * The post's author hides their posts from logged-out viewers (the
	 * !no-unauthenticated self-label), so Bluesky won't embed it and the UI
	 * links to it instead of offering a preview.
	 */
	private boolean loginRequired;

	public BlueskyPostElement() {
		super();
	}

	public BlueskyPostElement(RecordResponse<Post> response) {
		super();
		this.setType(TYPE);
		//this.setPostedByUser(new TwitterUser(status.getUser()));
		this.setPostedOnDate(response.getValue().getCreatedAt());
		this.setDescription(response.getValue().getText());
		this.setReference(reference(response.getUri(), response.getCid()));
		this.setUri(response.getUri());
	}

	/**
	 * A timeline item, mapped the same way TweetElement mapped a tweet.
	 * <p>
	 * For a repost (like a retweet) the element keeps who reposted it and when,
	 * and takes everything else (text, provider ID, URL, counts) from the
	 * original post.
	 */
	public BlueskyPostElement(FeedViewPost item) {
		super();
		PostView post = item.getPost();
		FeedReason reason = item.getReason();
		this.setType(TYPE);
		if (reason!=null && reason.isRepost()) {
			this.setPostedByUser(new BlueskyUser(reason.getBy()));
			this.setPostedOnDate(parseDate(reason.getIndexedAt()));
		} else {
			this.setPostedByUser(new BlueskyUser(post.getAuthor()));
			ZonedDateTime createdAt = post.getRecord()!=null ? parseDate(post.getRecord().getCreatedAt()) : null;
			this.setPostedOnDate(createdAt!=null ? createdAt : parseDate(post.getIndexedAt()));
		}
		this.setPaginationId(sortAt(item));
		this.setDescription(post.getRecord()!=null ? post.getRecord().getText() : null);
		this.setProviderId(post.getUri());
		this.setUrl(postUrl(post));
		this.setUri(post.getUri());
		this.setReference(reference(post.getUri(), post.getCid()));
		// Goes by the post's author, not whoever reposted it
		this.loginRequired = post.getAuthor()!=null && post.getAuthor().hasNoUnauthenticatedLabel();
		this.setAlternateLinks(new ArrayList<>());
		if (!loginRequired) {
			this.getAlternateLinks().add(new AlternateLink(
					"https://embed.bsky.app/oembed?url="+URLEncoder.encode(getUrl(), StandardCharsets.UTF_8),
					APPLICATION_JSON_OEMBED));
		}
		this.setReshares(Collections.singletonList(
				new ReshareCount(post.getRepostCount(), BlueskyFeedType.getInstance())));
		this.likes = new LikeCount(post.getLikeCount());
	}

	public LikeCount getLikes() {
		return likes;
	}

	public boolean isLoginRequired() {
		return loginRequired;
	}

	public void setLoginRequired(boolean loginRequired) {
		this.loginRequired = loginRequired;
	}

	public void setLikes(LikeCount likes) {
		this.likes = likes;
	}

	/**
	 * When the item entered the feed, as Bluesky reports it: the repost time
	 * for a repost, otherwise when the post was indexed. Used as the
	 * pagination ID. It comes from the server, unlike the record's createdAt,
	 * which the posting client sets.
	 */
	public static String sortAt(FeedViewPost item) {
		FeedReason reason = item.getReason();
		if (reason!=null && reason.isRepost() && reason.getIndexedAt()!=null) {
			return reason.getIndexedAt();
		}
		return item.getPost().getIndexedAt();
	}

	/**
	 * Parses an AT Protocol datetime leniently: null if it's missing or
	 * malformed, rather than failing the whole page.
	 */
	public static ZonedDateTime parseDate(String datetime) {
		if (datetime==null) {
			return null;
		}
		try {
			return OffsetDateTime.parse(datetime).toZonedDateTime();
		} catch (DateTimeParseException e) {
			try {
				return Instant.parse(datetime).atZone(ZoneOffset.UTC);
			} catch (DateTimeParseException e2) {
				return null;
			}
		}
	}

	/**
	 * Web URL of a post: https://bsky.app/profile/{handle or DID}/post/{record key}
	 */
	static String postUrl(PostView post) {
		String uri = post.getUri();
		return BlueskyUser.profileUrl(post.getAuthor())+"/post/"+uri.substring(uri.lastIndexOf('/')+1);
	}

	private static String reference(String uri, String cid)  {
		ObjectMapper mapper = new ObjectMapper();
		MessageReference ref = new MessageReference(uri, cid);
		try {
			return mapper.writeValueAsString(ref);
		} catch (JsonProcessingException e) {
			throw new RuntimeException(e);
		}
	}

}
