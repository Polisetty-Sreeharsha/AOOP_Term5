import java.util.*;

/**
 * Case Study 3: University Course Registration System - Interfaces, Abstract & Sealed Classes
 * Compile: javac CaseStudy3CourseRegistration.java
 * Run:     java CaseStudy3CourseRegistration
 */
public class CaseStudy3CourseRegistration {

    // ---------- 1. ROLE-BASED ISP INTERFACES ----------
    interface Registerable {
        boolean registerStudent(String studentId);
        boolean dropStudent(String studentId);
        int enrolledCount();
        int maxCapacity();
    }

    interface Assessable {
        double calculateFinalGrade(double internalMarks, double examMarks);
        String gradingRubric();
    }

    interface PrerequisiteCheckable {
        Set<String> requiredCourses();
        default boolean meetsPrerequisites(Set<String> completed) {
            return completed != null && completed.containsAll(requiredCourses());
        }
    }

    interface LabAllocatable {
        String labRoom();
        int workstationCount();
    }

    interface ResearchSupervisable {
        String facultyAdvisor();
        String researchDomain();
    }

    // ---------- 2. SEALED ABSTRACT BASE CLASS (CLOSED HIERARCHY) ----------
    sealed abstract static class Course implements Registerable
            permits RegularCourse, LaboratoryCourse, ElectiveCourse, ResearchCourse {

        private final String code;
        private final String title;
        private final int credits;
        private final int capacity;
        private final Set<String> enrolled = new LinkedHashSet<>();

        protected Course(String code, String title, int credits, int capacity) {
            if (code == null || code.isBlank() || title == null || title.isBlank())
                throw new IllegalArgumentException("Course code and title required");
            if (credits <= 0 || capacity <= 0)
                throw new IllegalArgumentException("Credits and capacity must be positive");
            this.code = code;
            this.title = title;
            this.credits = credits;
            this.capacity = capacity;
        }

        public String code() { return code; }
        public String title() { return title; }
        public int credits() { return credits; }
        @Override public int maxCapacity() { return capacity; }
        @Override public int enrolledCount() { return enrolled.size(); }

        @Override
        public boolean registerStudent(String studentId) {
            if (studentId == null || studentId.isBlank() || enrolled.size() >= capacity) return false;
            return enrolled.add(studentId);
        }

        @Override
        public boolean dropStudent(String studentId) { return enrolled.remove(studentId); }
    }

    static final class RegularCourse extends Course implements Assessable, PrerequisiteCheckable {
        private final Set<String> prerequisites;

        RegularCourse(String code, String title, int credits, int capacity, Set<String> prerequisites) {
            super(code, title, credits, capacity);
            this.prerequisites = Set.copyOf(prerequisites);
        }

        @Override public Set<String> requiredCourses() { return prerequisites; }
        @Override public double calculateFinalGrade(double internal, double exam) { return internal * 0.4 + exam * 0.6; }
        @Override public String gradingRubric() { return "40% Internal + 60% End-Sem"; }
    }

    static final class LaboratoryCourse extends Course implements Assessable, PrerequisiteCheckable, LabAllocatable {
        private final Set<String> prerequisites;
        private final String labRoom;
        private final int workstations;

        LaboratoryCourse(String code, String title, int credits, int capacity,
                         Set<String> prerequisites, String labRoom, int workstations) {
            super(code, title, credits, capacity);
            this.prerequisites = Set.copyOf(prerequisites);
            this.labRoom = labRoom;
            this.workstations = workstations;
        }

        @Override public Set<String> requiredCourses() { return prerequisites; }
        @Override public String labRoom() { return labRoom; }
        @Override public int workstationCount() { return workstations; }
        @Override public double calculateFinalGrade(double labWork, double practicalExam) { return labWork * 0.6 + practicalExam * 0.4; }
        @Override public String gradingRubric() { return "60% Weekly Lab + 40% Practical"; }
    }

    static final class ElectiveCourse extends Course implements Assessable {
        private final String track;

        ElectiveCourse(String code, String title, int credits, int capacity, String track) {
            super(code, title, credits, capacity);
            this.track = track;
        }

        public String track() { return track; }
        @Override public double calculateFinalGrade(double project, double seminar) { return project * 0.7 + seminar * 0.3; }
        @Override public String gradingRubric() { return "70% Project + 30% Seminar"; }
    }

    static final class ResearchCourse extends Course implements PrerequisiteCheckable, ResearchSupervisable {
        private final Set<String> prerequisites;
        private final String advisor;
        private final String domain;

        ResearchCourse(String code, String title, int credits, int capacity,
                       Set<String> prerequisites, String advisor, String domain) {
            super(code, title, credits, capacity);
            this.prerequisites = Set.copyOf(prerequisites);
            this.advisor = advisor;
            this.domain = domain;
        }

        @Override public Set<String> requiredCourses() { return prerequisites; }
        @Override public String facultyAdvisor() { return advisor; }
        @Override public String researchDomain() { return domain; }
    }

    // ---------- 3. EXHAUSTIVE PATTERN MATCHING OVER SEALED HIERARCHY ----------
    static String formatCourseSummary(Course course) {
        return switch (course) {
            case RegularCourse r -> r.code() + " [Regular] -> " + r.gradingRubric();
            case LaboratoryCourse l -> l.code() + " [Lab @" + l.labRoom() + "] -> " + l.workstationCount() + " PCs";
            case ElectiveCourse e -> e.code() + " [Elective: " + e.track() + "] -> " + e.gradingRubric();
            case ResearchCourse res -> res.code() + " [Research] -> Advisor: " + res.facultyAdvisor();
        };
    }

    public static void main(String[] args) {
        System.out.println("=== Case Study 3: University Course Registration System ===");
        Set<String> completed = Set.of("CS101", "CS201");

        List<Course> catalog = List.of(
                new RegularCourse("CS301", "Advanced OOP", 4, 60, Set.of("CS101", "CS201")),
                new LaboratoryCourse("CS302L", "OS Kernel Lab", 2, 30, Set.of("CS201"), "C-404", 35),
                new ElectiveCourse("HU401", "Design Thinking", 3, 50, "Open Elective"),
                new ResearchCourse("CS499", "Honors Thesis", 6, 5, Set.of("CS101", "CS201"), "Dr. Rao", "AI Systems")
        );

        for (Course c : catalog) {
            System.out.println(formatCourseSummary(c));
            boolean eligible = !(c instanceof PrerequisiteCheckable pc) || pc.meetsPrerequisites(completed);
            if (eligible && c.registerStudent("2500030123")) {
                System.out.println("  Registered 2500030123 (" + c.enrolledCount() + "/" + c.maxCapacity() + ")");
            }
            if (c instanceof Assessable a) {
                System.out.println("  Sample Grade: " + a.calculateFinalGrade(85, 90));
            }
        }
    }
}
