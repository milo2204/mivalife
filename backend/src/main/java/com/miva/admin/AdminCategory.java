package com.miva.admin;

import java.util.List;

/**
 * A class category on the admin page. Mirrored by AdminCategory in frontend/src/admin/adminTypes.ts.
 *
 * @param classes names of the classes in it (hidden ones too); a category with classes can't be deleted
 * @param nameEs  Spanish name for the website's Spanish page; null = the English one is shown
 */
public record AdminCategory(long id, String slug, String name, int sortOrder, List<String> classes, String nameEs) {
}
