package com.miva.admin;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.miva.domain.PaymentStatus;
import com.miva.security.StudioUser;

import jakarta.validation.Valid;

/**
 * The admin page's API. Every call needs a signed-in user (SecurityConfig) with the permission named
 * on each method. Permissions come from the user's role and the roles it inherits (table role).
 *
 *   GET    /api/admin/classes                        every class with its weekly times
 *   GET    /api/admin/options                        categories and instructors for the forms
 *   POST   /api/admin/classes                        add a class                  classes.manage
 *   PUT    /api/admin/classes/{id}                   edit (or hide/show) a class  classes.manage
 *   GET    /api/admin/categories                     categories with their classes  classes.manage
 *   POST   /api/admin/categories                     add a category               classes.manage
 *   PUT    /api/admin/categories/{id}                rename / reorder a category  classes.manage
 *   DELETE /api/admin/categories/{id}                delete an empty category     classes.manage
 *   GET    /api/admin/classes/{id}/usage            registrations a delete would remove  classes.manage
 *   DELETE /api/admin/classes/{id}                   delete a class and all its bookings  classes.manage
 *   POST   /api/admin/classes/{id}/image             set the card's photo (multipart "image")  classes.manage
 *   DELETE /api/admin/classes/{id}/image             remove the card's photo      classes.manage
 *   POST   /api/admin/classes/{id}/schedules         add a weekly time            schedules.manage
 *   DELETE /api/admin/schedules/{id}                 remove a weekly time         schedules.manage
 *   GET    /api/admin/registration-months            months and whether they're open
 *   POST   /api/admin/registration-months/{2027-01}  open a month                 registration_months.manage
 *   DELETE /api/admin/registration-months/{2027-01}  close a month                registration_months.manage
 *   GET    /api/admin/students                       registered students and their classes  registrations.view
 *   POST   /api/admin/students/{id}/payment          mark paid / not paid, emails the student  payments.verify
 *   POST   /api/admin/students/{id}/bookings/delete  delete a class line (whole bundle)  registrations.delete
 *   DELETE /api/admin/students/{id}                  delete a student and all their bookings  registrations.delete
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private static final String CLASSES = "hasAuthority('classes.manage')";
    private static final String SCHEDULES = "hasAuthority('schedules.manage')";
    private static final String MONTHS = "hasAuthority('registration_months.manage')";
    private static final String REGISTRATIONS = "hasAuthority('registrations.view')";

    private static final String PAYMENTS = "hasAuthority('payments.verify')";
    private static final String DELETE_REGISTRATIONS = "hasAuthority('registrations.delete')";

    private final StudioAdmin admin;
    private final StudentRegistrations students;
    private final PaymentCheckMailer paymentMailer;

    public AdminController(StudioAdmin admin, StudentRegistrations students, PaymentCheckMailer paymentMailer) {
        this.admin = admin;
        this.students = students;
        this.paymentMailer = paymentMailer;
    }

    /** Everyone who registered (in person, Zelle or free first classes), most recent first. Admins only. */
    @GetMapping("/students")
    @PreAuthorize(REGISTRATIONS)
    public List<RegisteredStudent> students() {
        return students.list();
    }

    /**
     * Paid / Not paid on the "Registered students" page. Saved first, then the student is emailed in the
     * background: Paid = "we verified your payment", Not paid = "we could not verify it, please pay".
     * Back to not checked (PENDING) sends nothing.
     */
    @PostMapping("/students/{id}/payment")
    @PreAuthorize(PAYMENTS)
    public PaymentResult markPayment(@PathVariable long id, @Valid @RequestBody PaymentForm form,
                                     @AuthenticationPrincipal StudioUser user) {
        StudentRegistrations.PaymentCheck check =
                students.markPayment(id, form.bookingIds(), form.status(), user.getUsername());
        boolean emailing = form.status() != PaymentStatus.PENDING && paymentMailer.isOn();
        if (emailing) {
            paymentMailer.paymentChecked(check.name(), check.email(), form.status(), check.dates());
        }
        return new PaymentResult(check.student(), emailing);
    }

    /** Deletes one class line of a student (a bundle's classes all go). No email. */
    @PostMapping("/students/{id}/bookings/delete")
    @PreAuthorize(DELETE_REGISTRATIONS)
    public BookingsDeleted deleteBookings(@PathVariable long id, @Valid @RequestBody DeleteBookingsForm form,
                                          @AuthenticationPrincipal StudioUser user) {
        return students.deleteBookings(id, form.bookingIds(), user.getUsername());
    }

    /** Deletes a student with all their registrations. No email. */
    @DeleteMapping("/students/{id}")
    @PreAuthorize(DELETE_REGISTRATIONS)
    public BookingsDeleted deleteStudent(@PathVariable long id, @AuthenticationPrincipal StudioUser user) {
        return students.deleteStudent(id, user.getUsername());
    }

    @GetMapping("/classes")
    @PreAuthorize(CLASSES)
    public List<AdminClass> classes() {
        return admin.listClasses();
    }

    @GetMapping("/options")
    @PreAuthorize(CLASSES)
    public AdminOptions options() {
        return admin.options();
    }

    @PostMapping("/classes")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CLASSES)
    public AdminClass addClass(@Valid @RequestBody ClassForm form, @AuthenticationPrincipal StudioUser user) {
        return admin.addClass(form, user.getUsername());
    }

    @PutMapping("/classes/{id}")
    @PreAuthorize(CLASSES)
    public AdminClass updateClass(@PathVariable long id, @Valid @RequestBody ClassForm form,
                                  @AuthenticationPrincipal StudioUser user) {
        return admin.updateClass(id, form, user.getUsername());
    }

    /** Class categories (the website's filters), each with its classes. */
    @GetMapping("/categories")
    @PreAuthorize(CLASSES)
    public List<AdminCategory> categories() {
        return admin.listCategories();
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(CLASSES)
    public List<AdminCategory> addCategory(@Valid @RequestBody CategoryForm form,
                                           @AuthenticationPrincipal StudioUser user) {
        return admin.addCategory(form, user.getUsername());
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize(CLASSES)
    public List<AdminCategory> updateCategory(@PathVariable long id, @Valid @RequestBody CategoryForm form,
                                              @AuthenticationPrincipal StudioUser user) {
        return admin.updateCategory(id, form, user.getUsername());
    }

    /** Only an empty category can be deleted (409 lists its classes otherwise). */
    @DeleteMapping("/categories/{id}")
    @PreAuthorize(CLASSES)
    public List<AdminCategory> deleteCategory(@PathVariable long id, @AuthenticationPrincipal StudioUser user) {
        return admin.deleteCategory(id, user.getUsername());
    }

    /** How many students registered for a class and how many paid: shown before deleting it. */
    @GetMapping("/classes/{id}/usage")
    @PreAuthorize(CLASSES)
    public ClassUsage classUsage(@PathVariable long id) {
        return admin.usage(id);
    }

    /** Deletes a class with its weekly times, dates and every registration for it. Returns what was deleted. */
    @DeleteMapping("/classes/{id}")
    @PreAuthorize(CLASSES)
    public ClassUsage deleteClass(@PathVariable long id, @AuthenticationPrincipal StudioUser user) {
        return admin.deleteClass(id, user.getUsername());
    }

    /** Sets or replaces the photo on the class's card: a JPEG, PNG or WEBP of at most 5 MB. */
    @PostMapping(path = "/classes/{id}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(CLASSES)
    public AdminClass setPhoto(@PathVariable long id, @RequestPart(name = "image", required = false) MultipartFile image,
                               @AuthenticationPrincipal StudioUser user) {
        return admin.setPhoto(id, ClassPhoto.from(image), user.getUsername());
    }

    @DeleteMapping("/classes/{id}/image")
    @PreAuthorize(CLASSES)
    public AdminClass removePhoto(@PathVariable long id, @AuthenticationPrincipal StudioUser user) {
        return admin.removePhoto(id, user.getUsername());
    }

    @PostMapping("/classes/{id}/schedules")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize(SCHEDULES)
    public AdminClass addSlot(@PathVariable long id, @Valid @RequestBody SlotForm form,
                              @AuthenticationPrincipal StudioUser user) {
        return admin.addSlot(id, form, user.getUsername());
    }

    @DeleteMapping("/schedules/{id}")
    @PreAuthorize(SCHEDULES)
    public AdminClass removeSlot(@PathVariable long id, @AuthenticationPrincipal StudioUser user) {
        return admin.removeSlot(id, user.getUsername());
    }

    @GetMapping("/registration-months")
    @PreAuthorize(MONTHS)
    public List<MonthStatus> months() {
        return admin.months();
    }

    @PostMapping("/registration-months/{month}")
    @PreAuthorize(MONTHS)
    public List<MonthStatus> openMonth(@PathVariable String month, @AuthenticationPrincipal StudioUser user) {
        return admin.openMonth(parseMonth(month), user.getUserId(), user.getUsername());
    }

    @DeleteMapping("/registration-months/{month}")
    @PreAuthorize(MONTHS)
    public List<MonthStatus> closeMonth(@PathVariable String month, @AuthenticationPrincipal StudioUser user) {
        return admin.closeMonth(parseMonth(month), user.getUsername());
    }

    private static YearMonth parseMonth(String month) {
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "month must look like 2027-01");
        }
    }
}
