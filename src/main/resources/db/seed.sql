-- Sample seed data for local development and manual testing.

INSERT INTO skills (id, name, display_name) VALUES
    ('11111111-1111-1111-1111-111111111101', 'java', 'Java'),
    ('11111111-1111-1111-1111-111111111102', 'spring boot', 'Spring Boot'),
    ('11111111-1111-1111-1111-111111111103', 'postgresql', 'PostgreSQL'),
    ('11111111-1111-1111-1111-111111111104', 'kafka', 'Kafka'),
    ('11111111-1111-1111-1111-111111111105', 'kubernetes', 'Kubernetes'),
    ('11111111-1111-1111-1111-111111111106', 'react', 'React'),
    ('11111111-1111-1111-1111-111111111107', 'typescript', 'TypeScript'),
    ('11111111-1111-1111-1111-111111111108', 'python', 'Python'),
    ('11111111-1111-1111-1111-111111111109', 'aws', 'AWS'),
    ('11111111-1111-1111-1111-111111111110', 'docker', 'Docker')
ON CONFLICT (name) DO NOTHING;

INSERT INTO candidates (
    id, full_name, email, phone, location, current_title, years_of_experience,
    status, source, expected_salary, currency, notice_period_days, resume_url, notes
) VALUES
    (
        '22222222-2222-2222-2222-222222222201',
        'Aarav Sharma',
        'aarav.sharma@example.com',
        '+91-9876543210',
        'Bengaluru',
        'Senior Backend Engineer',
        7,
        'INTERVIEW',
        'LINKEDIN',
        145000.00,
        'USD',
        30,
        'https://example.com/resumes/aarav-sharma.pdf',
        'Strong distributed systems background and PostgreSQL tuning experience.'
    ),
    (
        '22222222-2222-2222-2222-222222222202',
        'Maya Patel',
        'maya.patel@example.com',
        '+1-415-555-0142',
        'San Francisco',
        'Staff Software Engineer',
        10,
        'OFFER',
        'REFERRAL',
        210000.00,
        'USD',
        15,
        'https://example.com/resumes/maya-patel.pdf',
        'Referred by platform team lead. Led Kubernetes migration.'
    ),
    (
        '22222222-2222-2222-2222-222222222203',
        'Rohan Verma',
        'rohan.verma@example.com',
        '+91-9123456780',
        'Bengaluru',
        'Full Stack Engineer',
        4,
        'SCREENING',
        'CAREERS_PAGE',
        95000.00,
        'USD',
        60,
        'https://example.com/resumes/rohan-verma.pdf',
        'Solid Java backend plus React/TypeScript frontend delivery.'
    ),
    (
        '22222222-2222-2222-2222-222222222204',
        'Elena Rostova',
        'elena.rostova@example.com',
        '+44-20-7946-0958',
        'London',
        'Backend Engineer',
        3,
        'NEW',
        'JOB_BOARD',
        85000.00,
        'USD',
        30,
        'https://example.com/resumes/elena-rostova.pdf',
        'Clean API design samples. Interested in platform roles.'
    ),
    (
        '22222222-2222-2222-2222-222222222205',
        'Kabir Nair',
        'kabir.nair@example.com',
        '+91-9988776655',
        'Hyderabad',
        'Data Platform Engineer',
        6,
        'HIRED',
        'AGENCY',
        130000.00,
        'USD',
        0,
        'https://example.com/resumes/kabir-nair.pdf',
        'Strong event-driven pipeline architecture using Kafka and Python.'
    )
ON CONFLICT DO NOTHING;

INSERT INTO candidate_skills (candidate_id, skill_id) VALUES
    ('22222222-2222-2222-2222-222222222201', '11111111-1111-1111-1111-111111111101'),
    ('22222222-2222-2222-2222-222222222201', '11111111-1111-1111-1111-111111111102'),
    ('22222222-2222-2222-2222-222222222201', '11111111-1111-1111-1111-111111111103'),
    ('22222222-2222-2222-2222-222222222201', '11111111-1111-1111-1111-111111111104'),
    ('22222222-2222-2222-2222-222222222202', '11111111-1111-1111-1111-111111111101'),
    ('22222222-2222-2222-2222-222222222202', '11111111-1111-1111-1111-111111111105'),
    ('22222222-2222-2222-2222-222222222202', '11111111-1111-1111-1111-111111111109'),
    ('22222222-2222-2222-2222-222222222202', '11111111-1111-1111-1111-111111111110'),
    ('22222222-2222-2222-2222-222222222203', '11111111-1111-1111-1111-111111111101'),
    ('22222222-2222-2222-2222-222222222203', '11111111-1111-1111-1111-111111111102'),
    ('22222222-2222-2222-2222-222222222203', '11111111-1111-1111-1111-111111111106'),
    ('22222222-2222-2222-2222-222222222203', '11111111-1111-1111-1111-111111111107'),
    ('22222222-2222-2222-2222-222222222204', '11111111-1111-1111-1111-111111111101'),
    ('22222222-2222-2222-2222-222222222204', '11111111-1111-1111-1111-111111111103'),
    ('22222222-2222-2222-2222-222222222204', '11111111-1111-1111-1111-111111111110'),
    ('22222222-2222-2222-2222-222222222205', '11111111-1111-1111-1111-111111111104'),
    ('22222222-2222-2222-2222-222222222205', '11111111-1111-1111-1111-111111111108'),
    ('22222222-2222-2222-2222-222222222205', '11111111-1111-1111-1111-111111111109')
ON CONFLICT DO NOTHING;
