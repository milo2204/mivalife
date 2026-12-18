package com.miva.announcements;

/**
 * One slide of the home page's announcements carousel, in the website's language. Mirrored by
 * AnnouncementSlide in frontend/src/types.ts.
 *
 * @param body      the formatted text under the title, as safe HTML (cleaned when saved); null = none
 * @param imageUrl  e.g. "/api/announcements/3/image?v=1803992400000"; null = no image
 * @param linkLabel the button's text; null = no button
 * @param linkUrl   where the button goes: "/#classes" or "https://…"; null = no button
 */
public record AnnouncementSlide(long id, String title, String body, String imageUrl, String linkLabel,
                                String linkUrl) {
}
