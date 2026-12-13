package com.eventsphere.config;

import com.eventsphere.entity.University;
import com.eventsphere.repository.UniversityRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Discovery catalogue of genuine Indian universities. Runs last so dev-seeded
 * universities are preserved. Entries are identity/contact facts only
 * (verified=false): no affiliation with any college is inferred, and no
 * accreditation is asserted.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
public class UniversityCatalogueInitializer implements CommandLineRunner {

    private final UniversityRepository universities;

    public UniversityCatalogueInitializer(UniversityRepository universities) {
        this.universities = universities;
    }

    @Override
    public void run(String... args) {
        UNIVERSITIES.forEach(u -> {
            if (universities.findByCode(u.getCode()).isEmpty()) {
                universities.save(u);
            }
        });
    }

    private static University university(String name, String code, String location, String state, String website) {
        University u = new University();
        u.setName(name);
        u.setCode(code);
        u.setLocation(location);
        u.setState(state);
        u.setWebsite(website);
        u.setVerified(false);
        return u;
    }

    private static final List<University> UNIVERSITIES = List.of(
            university("Visvesvaraya Technological University", "VTU", "Belagavi", "Karnataka", "https://vtu.ac.in"),
            university("Bengaluru City University", "BCU", "Bengaluru", "Karnataka", "https://bcu.ac.in"),
            university("Bangalore University", "BU", "Bengaluru", "Karnataka", "https://bangaloreuniversity.ac.in"),
            university("University of Mysore", "UOM", "Mysuru", "Karnataka", "https://www.uni-mysore.ac.in"),
            university("Karnataka State Open University", "KSOU", "Mysuru", "Karnataka", "https://www.ksoumysuru.ac.in"),
            university("University of Mumbai", "MU", "Mumbai", "Maharashtra", "https://mu.ac.in"),
            university("Savitribai Phule Pune University", "SPPU", "Pune", "Maharashtra", "https://www.unipune.ac.in"),
            university("University of Delhi", "DU", "Delhi", "Delhi", "https://www.du.ac.in"),
            university("Anna University", "ANNA", "Chennai", "Tamil Nadu", "https://www.annauniv.edu"),
            university("University of Madras", "UNOM", "Chennai", "Tamil Nadu", "https://www.unom.ac.in"),
            university("Jawaharlal Nehru Technological University Hyderabad", "JNTUH", "Hyderabad", "Telangana", "https://jntuh.ac.in"),
            university("Osmania University", "OU", "Hyderabad", "Telangana", "https://www.osmania.ac.in"),
            university("Jawaharlal Nehru Technological University Kakinada", "JNTUK", "Kakinada", "Andhra Pradesh", "https://jntukakinada.edu.in"),
            university("University of Kerala", "KU", "Thiruvananthapuram", "Kerala", "https://www.keralauniversity.ac.in"),
            university("Gujarat Technological University", "GTU", "Ahmedabad", "Gujarat", "https://www.gtu.ac.in"),
            university("Dr. A.P.J. Abdul Kalam Technical University", "AKTU", "Lucknow", "Uttar Pradesh", "https://aktu.ac.in"),
            university("Chandigarh University", "CU", "Mohali", "Punjab", "https://www.cuchd.in"),
            university("Amity University, Uttar Pradesh", "AMITY", "Noida", "Uttar Pradesh", "https://www.amity.edu"),
            university("SRM Institute of Science and Technology", "SRM", "Kattankulathur", "Tamil Nadu", "https://www.srmist.edu.in"),
            university("Vellore Institute of Technology", "VIT", "Vellore", "Tamil Nadu", "https://vit.ac.in")
    );
}
