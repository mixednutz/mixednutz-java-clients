package net.mixednutz.api.bluesky.model;

import org.springframework.social.bluesky.api.Profile;

import net.mixednutz.api.core.model.Image;
import net.mixednutz.api.core.model.UserSmall;

/**
 * A Bluesky account, mapped the same way TwitterUser mapped a Twitter user.
 */
public class BlueskyUser extends UserSmall {

	/** Handle Bluesky reports when an account's handle doesn't verify. */
	static final String INVALID_HANDLE = "handle.invalid";

	public BlueskyUser() {
		super();
	}

	public BlueskyUser(Profile profile) {
		super();
		this.setProviderId(profile.getDid());
		this.setUrl(profileUrl(profile));
		this.setUri("/xrpc/app.bsky.actor.getProfile?actor="+profile.getDid());
		this.setUsername("@"+profile.getHandle());
		this.setDisplayName(profile.getDisplayName()!=null && !profile.getDisplayName().isBlank()
				? profile.getDisplayName() : profile.getHandle());
		if (profile.getAvatar()!=null) {
			this.setAvatar(new Image(profile.getAvatar(), getUsername()+"'s profile image"));
		}
		// Bluesky has no protected accounts. The closest thing is the
		// !no-unauthenticated self-label: "don't show me to logged-out viewers".
		this.setPrivate(profile.hasNoUnauthenticatedLabel());
	}

	/**
	 * Profile web URL. Uses the handle, or the DID when the handle doesn't
	 * verify (bsky.app accepts either).
	 */
	static String profileUrl(Profile profile) {
		return "https://bsky.app/profile/"+profileKey(profile);
	}

	static String profileKey(Profile profile) {
		String handle = profile.getHandle();
		return handle==null || INVALID_HANDLE.equals(handle) ? profile.getDid() : handle;
	}

}
