package com.skateshop.identity.application;

import com.skateshop.common.error.NotFoundException;
import com.skateshop.identity.domain.Address;
import com.skateshop.identity.infra.AddressRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** FR-IDN-03. Every lookup is scoped by owner; someone else's address is a 404. */
@Service
public class AddressService {

    private final AddressRepository addresses;
    private final Clock clock;

    public AddressService(AddressRepository addresses, Clock clock) {
        this.addresses = addresses;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<AddressView> list(Long userId) {
        return addresses.findByUserIdOrderByDefaultAddressDescCreatedAtAsc(userId).stream()
                .map(AddressView::of).toList();
    }

    @Transactional(readOnly = true)
    public AddressView getForUser(Long addressId, Long userId) {
        return AddressView.of(load(addressId, userId));
    }

    @Transactional(readOnly = true)
    public Optional<AddressView> findDefault(Long userId) {
        return addresses.findFirstByUserIdAndDefaultAddressTrue(userId).map(AddressView::of);
    }

    @Transactional
    public AddressView create(Long userId, AddressForm form) {
        Address address = new Address(userId, Instant.now(clock));
        apply(address, form);
        boolean first = addresses.countByUserId(userId) == 0;
        if (first || form.isMakeDefault()) {
            clearDefault(userId);
            address.setDefault(true);
        }
        return AddressView.of(addresses.save(address));
    }

    @Transactional
    public void update(Long addressId, Long userId, AddressForm form) {
        Address address = load(addressId, userId);
        apply(address, form);
        if (form.isMakeDefault() && !address.isDefaultAddress()) {
            clearDefault(userId);
            address.setDefault(true);
        }
    }

    @Transactional
    public void makeDefault(Long addressId, Long userId) {
        Address address = load(addressId, userId);
        clearDefault(userId);
        address.setDefault(true);
    }

    @Transactional
    public void delete(Long addressId, Long userId) {
        Address address = load(addressId, userId);
        boolean wasDefault = address.isDefaultAddress();
        addresses.delete(address);
        addresses.flush();
        if (wasDefault) {
            addresses.findByUserIdOrderByDefaultAddressDescCreatedAtAsc(userId).stream()
                    .findFirst().ifPresent(a -> a.setDefault(true));
        }
    }

    private Address load(Long addressId, Long userId) {
        return addresses.findByIdAndUserId(addressId, userId).orElseThrow(() -> new NotFoundException("address"));
    }

    private void clearDefault(Long userId) {
        addresses.findFirstByUserIdAndDefaultAddressTrue(userId).ifPresent(a -> {
            a.setDefault(false);
            addresses.flush(); // partial unique index: only one default per user
        });
    }

    private static void apply(Address address, AddressForm f) {
        address.update(f.getRecipientName(), f.getPhone(), f.getLine1(), f.getSubdistrict(), f.getDistrict(),
                f.getProvince(), f.getPostalCode());
    }
}
