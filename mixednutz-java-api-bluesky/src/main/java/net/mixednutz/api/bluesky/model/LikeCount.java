package net.mixednutz.api.bluesky.model;

import net.mixednutz.api.model.ICount;

/**
 * Number of likes on a Bluesky post (like FavoriteCount was for Twitter).
 */
public class LikeCount implements ICount {

	private Integer count;

	public LikeCount() {
		super();
	}

	public LikeCount(Integer count) {
		super();
		this.count = count;
	}

	@Override
	public Integer getCount() {
		return count;
	}

	@Override
	public void setCount(Integer count) {
		this.count = count;
	}

}
