package org.springframework.social.bluesky.api;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * An account profile: app.bsky.actor.defs#profileViewDetailed (getProfile) or
 * #profileViewBasic (post authors and reposters in feeds).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class Profile {

	String did;
	String handle;
	String displayName;
	String description;
	String avatar;
	List<Label> labels;

	public String getDid() {
		return did;
	}
	public void setDid(String did) {
		this.did = did;
	}
	public String getHandle() {
		return handle;
	}
	public void setHandle(String handle) {
		this.handle = handle;
	}
	public String getDisplayName() {
		return displayName;
	}
	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}
	public String getDescription() {
		return description;
	}
	public void setDescription(String description) {
		this.description = description;
	}
	public String getAvatar() {
		return avatar;
	}
	public void setAvatar(String avatar) {
		this.avatar = avatar;
	}
	public List<Label> getLabels() {
		return labels;
	}
	public void setLabels(List<Label> labels) {
		this.labels = labels;
	}

	/**
	 * @return true if the account owner asked not to be shown to logged-out
	 *         viewers (the {@code !no-unauthenticated} self-label)
	 */
	@JsonIgnore
	public boolean hasNoUnauthenticatedLabel() {
		return labels!=null && labels.stream()
				.anyMatch(l->Label.NO_UNAUTHENTICATED.equals(l.getVal()));
	}

}
