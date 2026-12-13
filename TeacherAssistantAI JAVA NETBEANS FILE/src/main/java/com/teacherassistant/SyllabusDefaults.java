package com.teacherassistant;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Starting values taken from the sample syllabus (Mabini Colleges, Prof. Ed. 6) and the sample lesson plan
 * (Africa by David Diop). Everything can be changed in the forms and in the institution profile.
 */
final class SyllabusDefaults {
    private SyllabusDefaults() {}

    // -------------------------------------------------------- institution profile

    static Map<String, String> profile() {
        Map<String, String> m = new LinkedHashMap<>();
        m.put("institution", "MABINI COLLEGES, INC");
        m.put("address", "Daet, Camarines Norte");
        m.put("college", "COLLEGE OF EDUCATION");
        m.put("logo_left", "");
        m.put("logo_right", "");
        m.put("vision", "MABINI COLLEGES, INC. is an educational institution renowned for quality instruction, rigorous research, and creative innovation for human empowerment and societal development.");
        m.put("mission", "MABINI COLLEGES, INC. is dedicated to providing transformative education that nurtures the holistic well-being of learners, preparing them to succeed in the local and global communities.\n"
                + "It strives to make a lasting impact on society through quality learner-centered teaching, innovative research and allied services, inclusive academic programs, and strategic collaboration.");
        m.put("values", "MISSION-Orientation\nACCOUNTABILITY\nBENEVOLENCE\nINTEGRITY\nNURTURANCE\nINNOVATION");
        m.put("peo", "Graduates of the Teacher Education Program must:\n"
                + "\u2022 Demonstrate competence on teaching across the different learning areas in elementary education/demonstrate competence on teaching children with special needs/demonstrate competence in teaching preschool pupils/demonstrate competence on teaching in one of the learning areas in secondary schools particularly, Mathematics, English, Filipino, Social Studies, Culture and Arts, or Physical Education.\n"
                + "\u2022 Practice professional and ethical acts in the work place and other human relations;\n"
                + "\u2022 Participate in research activities to improve teaching-learning conditions;\n"
                + "\u2022 Engage in lifelong learning through graduate and post graduate studies, and training in the field;\n"
                + "\u2022 Demonstrate effective organizational communication for sound interpersonal relations; and\n"
                + "\u2022 Involve in service-oriented activities in the organization.");
        m.put("program_outcomes",
                "Articulate the rootedness of education in philosophical, socio-cultural, historical, psychological and political contexts\n"
                + "\u2022 Formulate one's own learner-centered teaching philosophy considering time-tested and modern educational theories;\n"
                + "\u2022 Decide for classroom methods that are aligned with diversity, and the evolution of the educational system;\n"
                + "\u2022 Apply theories of cognitive, socio-emotional development to help learners adjust with the changing learning environment;\n"
                + "\u2022 Explain how government policies, and legislation affects educational system.\n"
                + "Demonstrate mastery of subject matter/discipline\n"
                + "\u2022 Deliver lessons without factual errors and make immediate corrections when errors are committed;\n"
                + "\u2022 Align daily lessons targets with institutional curriculum design, national standard, and Sustainable Development Goals;\n"
                + "\u2022 Explain with depth and breadth the concepts using multiple examples, analogies, and varied representations anchored to learner levels.\n"
                + "Facilitate learning using a wide range of teaching methodologies and delivery modes appropriate to specific learners and their environment\n"
                + "\u2022 Utilize varied teaching strategies that are appropriate to certain group of learners;\n"
                + "\u2022 Modify the delivery of the content, classroom activities, assessment tasks appropriate to learning level, interest, learning styles;\n"
                + "\u2022 Employ both high-tech digital tools and instructional materials using indigenous and recycled stuff supporting contextualized teaching-learning.\n"
                + "Develop innovative curricula, instructional plans, teaching approaches, and resource for diverse learners\n"
                + "\u2022 Create instructional plans that provide enough opportunities for learners' engagement to support students with varying abilities and learning needs;\n"
                + "\u2022 Construct curriculum maps that integrate contemporary themes like global citizenship, artificial intelligence, or climate literacy;\n"
                + "\u2022 Design non-traditional teaching methods, such as flipped-classroom models, cross-disciplinary simulations, and the like.\n"
                + "Apply skills in the development and utilization of ICT to promote quality, relevant and sustainable educational practices\n"
                + "\u2022 Employ ICT tools (e.g., graphing software, calculators) to achieve specific learning outcomes;\n"
                + "\u2022 Facilitate students' use of digital tools in their research and in other scholarly activities;\n"
                + "\u2022 Utilize learning management systems (LMS) to ensure non-interrupted delivery of instruction.\n"
                + "Demonstrate a variety of thinking skills in planning, monitoring, assessing, and reporting learning processes and outcomes\n"
                + "\u2022 Narrow down complex learning standards into measurable learning targets, logical lesson progressions, and aligning assessment tasks;\n"
                + "\u2022 Monitor learner engagement and coping with the lessons to determine the need for adjustment of teaching approach and strategies;\n"
                + "\u2022 Employ varied assessment strategies that measure all levels of difficulty;\n"
                + "\u2022 Provide learners with prompt, appropriate, specific feedback to give them opportunities for learning improvement.\n"
                + "Practice professional and ethical teaching standards sensitive to the changing local, national, and global realities\n"
                + "\u2022 Conform to institutional regulations, national professional codes of ethics, such as the Philippines' Code of Ethics for Professional Teachers and civil service laws;\n"
                + "\u2022 Design content delivery and teaching materials in a way that responds to local and national trends and issues, and global conditions;\n"
                + "\u2022 Observe honesty and transparency in employing grading systems, institutional funds, and the like.\n"
                + "Pursue lifelong learning for personal and professional growth through varied experiential and field-based opportunities\n"
                + "\u2022 Engage in continuous learning through professional development and field-based experiences;\n"
                + "\u2022 Involve in conducting action researches to solve immediate classroom or school-based educational problems;\n"
                + "\u2022 Participate actively in professional organizations, teacher networks, and the like.");
        m.put("policies",
                "Attendance: Students are expected to make every effort to attend class. They are responsible for work missed during excused absences and will have time to catch up. It is students' responsibility to find out what work they have missed.\n"
                + "Class Participation: Quality work and class participation are required. Class participation assumes a balance between active listening and verbal interaction. If a student is scheduled to do an oral presentation but fails to come on time, the class will not wait for him/her, so he/she loses the chance to discuss, unless prior arrangement was made with the instructor or classmates regarding the absence or tardiness.\n"
                + "Examinations, Written Outputs, and Projects: Examinations and several written outputs are scheduled. Fact sheets, activity sheets, portfolios, etc. must be ready on the scheduled date. If a student is unable to comply on time, he/she must seek approval from the instructor ahead of time; otherwise, late work will not be accepted.\n"
                + "Behavior: Everyone is expected to exhibit behavioral standards applied to responsible adults. If a student is sick, he/she must inform the instructor ahead of time. All absences should be justified.\n"
                + "Inclusivity: Our classroom is a collaborative environment where everyone's perspective is welcomed and valued. Your different opinions rooted in your diverse background and orientation will definitely enrich this course. Please help me maintain a community built on mutual respect and open-mindedness.");
        m.put("grading",
                "| Institutional Rating System | Per Grading System (Pre-Mid, Midterm & Final) | Pre-Final Grading System |\n"
                + "|---|---|---|\n"
                + "| Pre-Mid 25% // Midterm 25% // Pre-final 25% // Final 25% // Total 100% | Examination 35% // Class Standing 45% // Quiz 15% // Recitation 25% // Attendance 5% // Project 20% | Examination 45% // Class Standing 35% // Quiz 15% // Recitation 15% // Attendance 5% // Project 20% |");
        m.put("measures", "To assess students' learning and attainment of course outcomes, various assessment methods are used such as written examinations, quizzes, recitation, reflective activities, graphic organizers, research outputs, and group discussions/reporting with an accompanying rubric. Rubrics and rating scales are provided to ensure fair and transparent evaluation of students' mastery of learner-centered teaching principles. Student feedback, classroom observations, and instructor reflections are also considered to improve teaching strategies and course implementation.");
        m.put("cqi", "Continuous improvement is practiced through regular review and updating of course content, learning activities, and assessment methods. Feedback from students, peer evaluation, and instructor reflections are used to identify areas for improvement. Course outcomes are reviewed and aligned with program outcomes, CHED standards for Teacher Education, and current developments in learner-centered psychology and pedagogy. Necessary adjustments are made to ensure that the course remains relevant and responsive to learners' needs and interests.");
        m.put("prep_name", "MARIEMHEL A. YARTE");
        m.put("prep_title", "College Instructor");
        m.put("rev_name", "MARIA TERESA B. RICERRA, EdD");
        m.put("rev_title", "Dean, CE");
        m.put("noted_name", "FE V. CANDELARIA, EdD");
        m.put("noted_title", "Vice President for Academic Affairs");
        return m;
    }

    // -------------------------------------------------------- course form (syllabus)

    static final String COURSE_CODE = "Prof. Ed. 6";
    static final String COURSE_TITLE = "Facilitating Learner-Centered Teaching";
    static final String COURSE_CREDITS = "3 units";
    static final String COURSE_DESCRIPTION = "This course explores the fundamental principles, processes and practices anchored on learner-centeredness and other educational psychologies as these apply to facilitate various teaching-learning delivery modes to enhance learning.";
    static final String SDG = "SDG 4 \u2013 Quality Education; SDG 3 \u2013 Good Health and Well-being";
    static final String HOURS = "3 hours/week";
    static final String DAYS = "Monday & Wednesday; Tuesday, Thursday, Friday & Saturday";
    static final String CONSULTATION = "Monday & Tuesday, 1:00 PM \u2013 3:00 PM, or via Messenger/email";
    static final String PREREQUISITE = "None";

    static final String COURSE_OUTCOMES =
            "Analyze the cognitive, metacognitive, motivational, and socio-cultural factors that affect learning.\n"
            + "\u2022 Distinguish the cognitive, metacognitive, motivational, and sociocultural factors that influence learners' participation and achievement.\n"
            + "\u2022 Examine how attention, memory, prior knowledge, self-regulation, beliefs, emotions, and motivation affect the learning process.\n"
            + "\u2022 Analyze learner profiles and classroom situations to determine factors that facilitate or impede learning.\n"
            + "Demonstrate understanding of various theories influencing learning and on motivation.\n"
            + "\u2022 Explain the fundamental principles of selected theories in learning and on motivation.\n"
            + "\u2022 Compare learning and developmental theories in terms of their view of the learner, learning process, teacher's role, and classroom application.\n"
            + "\u2022 Justify the relevance of selected psychological theories to contemporary teaching and learning contexts.\n"
            + "Draw educational implications of research findings related to child and adolescent learning and development along with the biological, linguistic, cognitive, social, and psychological dimensions.\n"
            + "\u2022 Summarize significant research findings related to child and adolescent learning and development.\n"
            + "\u2022 Relate research findings to learners' language use, cultural identity, social relationships, emotional well-being, and classroom participation.\n"
            + "\u2022 Draw evidence-based implications for curriculum planning, instructional delivery, classroom management, and assessment.\n"
            + "Apply the various psychological theories of learning and motivation to facilitate intrinsically motivated and self-directed learning.\n"
            + "\u2022 Select appropriate learning and motivation theories to address specific learner needs and classroom situations.\n"
            + "\u2022 Design learning activities that promote autonomy, competence, relevance, collaboration, and meaningful engagement.\n"
            + "\u2022 Apply strategies that develop learners' goal-setting, self-monitoring, reflection, and self-regulation skills.\n"
            + "Apply teaching strategies that develop critical and creative thinking, and/or other higher order thinking skills.\n"
            + "\u2022 Formulate questions and learning tasks that require analysis, evaluation, synthesis, problem-solving, and creation.\n"
            + "\u2022 Employ inquiry-based, problem-based, project-based, collaborative, and experiential learning strategies.\n"
            + "\u2022 Facilitate classroom discussions that require learners to provide evidence, examine assumptions, and defend conclusions.\n"
            + "Implement teaching strategies that are responsive to the learner's gender, needs, strengths, interests, and experiences.\n"
            + "\u2022 Design inclusive learning activities and materials that represent diverse genders, cultures, abilities, and lived experiences.\n"
            + "\u2022 Adapt content, instructional procedures, learning resources, grouping arrangements, and assessment tasks to address learner diversity.\n"
            + "\u2022 Employ gender-responsive and culturally responsive strategies that promote equity, respect, safety, and meaningful participation.\n"
            + "\u2022 Use differentiated instruction, scaffolding, flexible grouping, and appropriate learner support mechanisms.";

    /** label | topics | hours   (EXAM | name | dates marks an examination row) */
    static final String UNITS =
            "Orientation | Institutional and Department's VMGO; Course Syllabus Orientation | 3.5 hrs\n"
            + "Unit 1 | Introduction \u2014 Learner-Centered Teaching: Its Definition; Review of the Learner-Centered Psychological Principles; Metacognition | 6 hrs + 3 hrs\n"
            + "EXAM | Prelim Examination | September 17\u201320, 2025\n"
            + "Unit 2 | Behaviorist Perspective \u2014 Pavlov, Thorndike, Watson, and Skinner | 7.5 hrs\n"
            + "Unit 3 | Neo-Behaviorism (Tolman and Bandura) and the Cognitive Perspective (Gestalt, Information Processing, Gagne, Ausubel, Bruner) | 8 hrs\n"
            + "EXAM | Midterm Examination | October 17\u201321, 2025\n"
            + "Unit 4 | Cognitive Processes \u2014 Constructivism, Transfer of Learning, and Bloom's Taxonomy (Old and Revised) | 8 hrs\n"
            + "Unit 5 | Problem Solving and Creativity \u2014 Torrance's Framework and Creative Problem Solving (CPS) | 7 hrs\n"
            + "EXAM | Pre-Final Examination | November 19\u201322, 2025\n"
            + "Unit 6 | Focus on Classroom Processes \u2014 Motivation and the Classroom Climate | 7 hrs\n"
            + "EXAM | Final Examination | December 17\u201320, 2025";

    static final String REFERENCES =
            "Lucas, M. & Corpuz, B. (2020). Facilitating Learner-Centered Teaching and Learning. Lorimar Publishing, Inc., Cubao, Quezon City, Metro Manila.\n"
            + "Larioque, R., Jose, L., & Jugo, R. (2024). Facilitating Learner-Centered Teaching and Learning. Books Atbp. Publishing Corp., Barangay Drive, Mandaluyong City.";

    // -------------------------------------------------------- lesson plan form (sample: Africa by David Diop)

    static final String LESSON_SUBJECT = "English (Literature)";
    static final String LESSON_GRADE = "Grade 10";
    static final String LESSON_TOPIC = "Africa by David Diop";
    static final String LESSON_REFERENCE = "David Diop's poem (Africa)";
    static final String LESSON_MATERIALS = "Copies of the poem, lesson plan";
    static final String LESSON_CONCEPT = "In this lesson we will look at Diop's Africa as a piece of literature and a model for teaching and analyze the symbolism.";
    static final String LESSON_OBJECTIVES =
            "explain the author's purpose in writing the poem;\n"
            + "relate the message of the poem; and\n"
            + "perform a tableau using appropriate body movements and facial expressions to portray the themes of the poem.";
    static final String LESSON_EVALUATION =
            "Group Activity: \u201CPicture Carousel \u2013 A Living Picture of Africa\u201D\n"
            + "Instructions: The class will be divided into four groups. Each group will create a frozen scene or tableau using their bodies and facial expressions to represent an important theme or message from the poem Africa by David Diop. Each group will present its scene while one member briefly explains its meaning.\n"
            + "Assigned Themes:\n"
            + "\u2022 Group 1: The suffering and oppression of the African people.\n"
            + "\u2022 Group 2: The richness of African culture and heritage.\n"
            + "\u2022 Group 3: The struggle for freedom and hope.\n"
            + "\u2022 Group 4: The strength and resilience of a nation.\n"
            + "Expected Output: One frozen scene (tableau) per group, with a short explanation of its meaning.";
    static final String LESSON_ASSIGNMENT = "Based on the poem Africa by David Diop, identify at least three poems by other poets that explore similar themes, such as cultural identity, colonialism, oppression, freedom, racial discrimination, and national pride.";
}
